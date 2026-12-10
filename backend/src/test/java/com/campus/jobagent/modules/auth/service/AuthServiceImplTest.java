package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.config.AuthSecurityProperties;
import com.campus.jobagent.modules.auth.dto.ChangePasswordCommand;
import com.campus.jobagent.modules.auth.dto.LoginCommand;
import com.campus.jobagent.modules.auth.enums.CaptchaScene;
import com.campus.jobagent.modules.auth.enums.LoginFailureReason;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.vo.AuthCredentials;
import com.campus.jobagent.modules.auth.vo.LoginResultView;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.service.RolePermissionQueryService;
import com.campus.jobagent.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-10T02:00:00Z"),
            ZoneId.of("Asia/Shanghai"));
    private static final String JWT_SECRET =
            "test-jwt-secret-with-at-least-32-bytes-123456789";
    private static final String OLD_PASSWORD = "OldPass#2026";
    private static String oldPasswordHash;

    @Mock
    private CaptchaService captchaService;

    @Mock
    private AuthCredentialService credentialService;

    @Mock
    private RolePermissionQueryService rolePermissionQueryService;

    @Mock
    private LoginAttemptService loginAttemptService;

    @Mock
    private AuthLoginLogService loginLogService;

    @Mock
    private TokenSessionService tokenSessionService;

    @Mock
    private SysUserMapper userMapper;

    private PasswordService passwordService;
    private HmacSha256Service hmacService;
    private JwtTokenProvider jwtTokenProvider;
    private AuthServiceImpl authService;

    @BeforeAll
    static void createPasswordHash() {
        oldPasswordHash = new BCryptPasswordEncoder(12).encode(OLD_PASSWORD);
    }

    @BeforeEach
    void setUp() {
        passwordService = new PasswordService(new BCryptPasswordEncoder(12));
        hmacService = new HmacSha256Service(properties());
        jwtTokenProvider = new JwtTokenProvider(JWT_SECRET, 60, "test-issuer");
        LoginSuccessService successService = new LoginSuccessService(
                loginAttemptService,
                tokenSessionService,
                loginLogService);
        authService = new AuthServiceImpl(
                captchaService,
                credentialService,
                passwordService,
                rolePermissionQueryService,
                loginAttemptService,
                loginLogService,
                jwtTokenProvider,
                hmacService,
                successService,
                tokenSessionService,
                userMapper,
                CLOCK);
    }

    @Test
    void correctPasswordLoginCreatesTokenSessionAndSuccessLog() {
        when(credentialService.findByLoginAccount("student01"))
                .thenReturn(Optional.of(credentials()));
        when(rolePermissionQueryService.findRoleCodesByUserId(1L))
                .thenReturn(List.of("STUDENT"));

        LoginResultView result = authService.login(loginCommand(OLD_PASSWORD));

        assertFalse(result.accessToken().isBlank());
        assertEquals("Bearer", result.tokenType());
        assertEquals(List.of("STUDENT"), result.roles());
        String rawJti = jwtTokenProvider.parseClaims(result.accessToken()).getId();
        ArgumentCaptor<String> jtiHashCaptor = ArgumentCaptor.forClass(String.class);
        verify(loginAttemptService).resetAccount("student01");
        verify(tokenSessionService).createSession(
                jtiHashCaptor.capture(), eq(1L), any(), any(), any(), any());
        assertEquals(64, jtiHashCaptor.getValue().length());
        assertNotEquals(rawJti, jtiHashCaptor.getValue());
        verify(loginLogService).recordSuccess(eq(1L), eq("student01"), any(), any());
    }

    @Test
    void wrongPasswordFailsAndRecordsAttemptAndLog() {
        when(credentialService.findByLoginAccount("student01"))
                .thenReturn(Optional.of(credentials()));
        when(rolePermissionQueryService.findRoleCodesByUserId(1L))
                .thenReturn(List.of("STUDENT"));

        assertThrows(BizException.class,
                () -> authService.login(loginCommand("WrongPass#2026")));

        verify(loginAttemptService).recordFailure(eq("student01"), any());
        verify(loginLogService).recordFailure(
                eq(1L),
                eq("student01"),
                eq(LoginFailureReason.INVALID_CREDENTIALS),
                any(),
                any());
        verify(tokenSessionService, never()).createSession(
                anyString(), anyLong(), any(), any(), any(), any());
    }

    @Test
    void unknownAccountUsesSameCredentialError() {
        when(credentialService.findByLoginAccount("missing"))
                .thenReturn(Optional.empty());

        BizException exception = assertThrows(
                BizException.class,
                () -> authService.login(loginCommandFor("missing", OLD_PASSWORD)));

        assertEquals("账号或密码错误", exception.getMessage());
        verify(loginAttemptService).recordFailure(eq("missing"), any());
    }

    @Test
    void disabledAccountCannotLogin() {
        AuthCredentials disabled = credentialsWithStatus(0);
        when(credentialService.findByLoginAccount("student01"))
                .thenReturn(Optional.of(disabled));

        assertThrows(BizException.class,
                () -> authService.login(loginCommand(OLD_PASSWORD)));

        verify(loginLogService).recordFailure(
                eq(1L),
                eq("student01"),
                eq(LoginFailureReason.ACCOUNT_DISABLED),
                any(),
                any());
    }

    @Test
    void unverifiedStudentCannotLogin() {
        AuthCredentials unverified = new AuthCredentials(
                1L,
                "student01",
                oldPasswordHash,
                "张同学",
                "student@example.com",
                null,
                1,
                false);
        when(credentialService.findByLoginAccount("student01"))
                .thenReturn(Optional.of(unverified));
        when(rolePermissionQueryService.findRoleCodesByUserId(1L))
                .thenReturn(List.of("STUDENT"));

        assertThrows(BizException.class,
                () -> authService.login(loginCommand(OLD_PASSWORD)));

        verify(loginLogService).recordFailure(
                eq(1L),
                eq("student01"),
                eq(LoginFailureReason.EMAIL_NOT_VERIFIED),
                any(),
                any());
    }

    @Test
    void invalidCaptchaCannotLogin() {
        doThrow(new BizException(
                com.campus.jobagent.common.api.ResultCode.PARAM_INVALID,
                "验证码错误"))
                .when(captchaService)
                .verify(anyString(), eq(CaptchaScene.LOGIN), anyString());

        assertThrows(BizException.class,
                () -> authService.login(loginCommand(OLD_PASSWORD)));

        verify(loginLogService).recordFailure(
                isNull(),
                eq("student01"),
                eq(LoginFailureReason.CAPTCHA_INVALID),
                any(),
                any());
        verify(loginAttemptService, never()).recordFailure(anyString(), any());
    }

    @Test
    void lockedAccountCannotContinuePasswordVerification() {
        doThrow(new BizException(
                com.campus.jobagent.common.api.ResultCode.CONFLICT,
                "登录尝试次数过多，请稍后重试"))
                .when(loginAttemptService)
                .assertAllowed(eq("student01"), any());

        assertThrows(BizException.class,
                () -> authService.login(loginCommand(OLD_PASSWORD)));

        verify(credentialService, never()).findByLoginAccount(anyString());
        verify(loginLogService).recordFailure(
                isNull(),
                eq("student01"),
                eq(LoginFailureReason.ACCOUNT_LOCKED),
                any(),
                any());
    }

    @Test
    void logoutRevokesHashedSessionIdentifier() {
        String jti = "raw-jti-001";

        authService.logout(jti, 1L, "127.0.0.1", "test-agent");

        verify(tokenSessionService).revokeByJtiHash(
                eq(hmacService.hash(jti)),
                eq("LOGOUT"),
                eq(1L),
                eq("127.0.0.1"),
                eq("test-agent"));
    }

    @Test
    void changePasswordUpdatesHashAndRevokesAllSessions() {
        when(credentialService.findById(1L))
                .thenReturn(Optional.of(credentials()));
        when(userMapper.updatePassword(eq(1L), anyString(), any()))
                .thenReturn(1);

        authService.changePassword(changePasswordCommand(
                OLD_PASSWORD, "NewPass#2026"));

        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(userMapper).updatePassword(eq(1L), hashCaptor.capture(), any());
        assertTrue(passwordService.matches("NewPass#2026", hashCaptor.getValue()));
        assertFalse(passwordService.matches(OLD_PASSWORD, hashCaptor.getValue()));
        assertNotEquals(oldPasswordHash, hashCaptor.getValue());
        verify(tokenSessionService).revokeAllByUserId(
                eq(1L), eq("PASSWORD_CHANGED"), eq(1L), any(), any());
    }

    @Test
    void changePasswordRejectsWrongOldPassword() {
        when(credentialService.findById(1L))
                .thenReturn(Optional.of(credentials()));

        assertThrows(BizException.class,
                () -> authService.changePassword(changePasswordCommand(
                        "WrongPass#2026", "NewPass#2026")));

        verify(userMapper, never()).updatePassword(anyLong(), anyString(), any());
        verify(tokenSessionService, never()).revokeAllByUserId(
                anyLong(), anyString(), anyLong(), any(), any());
    }

    private LoginCommand loginCommand(String password) {
        return loginCommandFor("student01", password);
    }

    private LoginCommand loginCommandFor(String account, String password) {
        return new LoginCommand(
                account,
                password,
                "challenge",
                "7",
                "127.0.0.1",
                "test-agent");
    }

    private ChangePasswordCommand changePasswordCommand(
            String oldPassword,
            String newPassword) {
        return new ChangePasswordCommand(
                1L,
                oldPassword,
                newPassword,
                "127.0.0.1",
                "test-agent");
    }

    private AuthCredentials credentials() {
        return credentialsWithStatus(1);
    }

    private AuthCredentials credentialsWithStatus(int status) {
        return new AuthCredentials(
                1L,
                "student01",
                oldPasswordHash,
                "张同学",
                "student@example.com",
                LocalDateTime.now(CLOCK),
                status,
                false);
    }

    private AuthSecurityProperties properties() {
        AuthSecurityProperties properties = new AuthSecurityProperties();
        properties.setHmacSecret(
                "test-hmac-secret-with-at-least-32-bytes-123456");
        return properties;
    }
}

package com.campus.jobagent.modules.auth.controller;

import com.campus.jobagent.common.redis.RedisRateLimiter;
import com.campus.jobagent.modules.auth.dto.ChangePasswordCommand;
import com.campus.jobagent.modules.auth.dto.EmailCodeRequest;
import com.campus.jobagent.modules.auth.dto.RegisterCommand;
import com.campus.jobagent.modules.auth.enums.EmailCodePurpose;
import com.campus.jobagent.modules.auth.exception.EmailDeliveryUnavailableException;
import com.campus.jobagent.modules.auth.service.AuthService;
import com.campus.jobagent.modules.auth.service.CaptchaService;
import com.campus.jobagent.modules.auth.service.CurrentUserService;
import com.campus.jobagent.modules.auth.service.EmailCodeService;
import com.campus.jobagent.modules.auth.service.StudentRegistrationService;
import com.campus.jobagent.modules.auth.vo.CurrentUserView;
import com.campus.jobagent.modules.auth.vo.LoginUserView;
import com.campus.jobagent.modules.auth.vo.RegisterResultView;
import com.campus.jobagent.security.JwtPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.inOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private CaptchaService captchaService;

    @Mock
    private EmailCodeService emailCodeService;

    @Mock
    private StudentRegistrationService registrationService;

    @Mock
    private AuthService authService;

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private RedisRateLimiter rateLimiter;

    private MockMvc mockMvc;
    private AuthController controller;

    @BeforeEach
    void setUp() {
        controller = new AuthController(
                captchaService,
                emailCodeService,
                registrationService,
                authService,
                currentUserService,
                rateLimiter);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new AuthExceptionHandler())
                .build();

        JwtPrincipal principal = new JwtPrincipal(
                1L,
                "student01",
                "STUDENT",
                List.of("STUDENT"),
                "session-jti");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void disabledEmailSenderReturnsServiceUnavailable() throws Exception {
        when(emailCodeService.issue(
                eq("student@example.com"),
                isNull(),
                eq(com.campus.jobagent.modules.auth.enums.EmailCodePurpose.REGISTER),
                anyString()))
                .thenThrow(new EmailDeliveryUnavailableException("邮件发送通道尚未配置"));

        mockMvc.perform(post("/api/v1/auth/email-code")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email":"student@example.com",
                                  "purpose":"REGISTER",
                                  "captchaChallengeId":"captcha-id",
                                  "captchaAnswer":"7"
                                }
                                """))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value(503))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString("邮件发送服务暂不可用")));

        InOrder order = inOrder(captchaService, emailCodeService);
        order.verify(captchaService).verify(
                "captcha-id",
                com.campus.jobagent.modules.auth.enums.CaptchaScene.EMAIL_CODE,
                "7");
        order.verify(emailCodeService).issue(
                eq("student@example.com"),
                isNull(),
                eq(EmailCodePurpose.REGISTER),
                anyString());
    }

    @Test
    void publicEmailCodeEndpointRejectsUnofficialPurpose() {
        assertThrows(com.campus.jobagent.common.exception.BizException.class,
                () -> controller.emailCode(
                        new EmailCodeRequest(
                                "student@example.com",
                                EmailCodePurpose.PASSWORD_RESET,
                                "captcha-id",
                                "7"),
                        new org.springframework.mock.web.MockHttpServletRequest()));
    }

    @Test
    void currentUserResponseDoesNotExposeAuthenticationSecrets() throws Exception {
        when(currentUserService.getCurrentUser(1L)).thenReturn(new CurrentUserView(
                new LoginUserView(
                        1L,
                        "student01",
                        "张同学",
                        "student@example.com",
                        false),
                true,
                List.of("STUDENT"),
                List.of("page.home", "data.self"),
                List.of("menu.home"),
                null));

        String response = new ObjectMapper().writeValueAsString(
                controller.currentUser(jwtAuthentication()));

        org.junit.jupiter.api.Assertions.assertTrue(response.contains("\"userId\":1"));
        org.junit.jupiter.api.Assertions.assertTrue(response.contains("\"STUDENT\""));
        org.junit.jupiter.api.Assertions.assertTrue(response.contains("\"menu.home\""));
        assertFalse(response.contains("passwordHash"));
        assertFalse(response.contains("jtiHash"));
        assertFalse(response.contains("hmac"));
        assertFalse(response.contains("accessToken"));
    }

    @Test
    void forgedRoleFieldCannotChangeRegistrationRole() throws Exception {
        when(registrationService.register(any(RegisterCommand.class)))
                .thenReturn(new RegisterResultView(
                        20L,
                        "student01",
                        "student@example.com",
                        List.of("STUDENT"),
                        true));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[0]").value("STUDENT"));

        ArgumentCaptor<RegisterCommand> captor =
                ArgumentCaptor.forClass(RegisterCommand.class);
        verify(registrationService).register(captor.capture());
        assertEquals("student01", captor.getValue().username());
    }

    @Test
    void changePasswordUsesAuthenticatedUserId() throws Exception {
        controller.changePassword(
                new com.campus.jobagent.modules.auth.dto.ChangePasswordRequest(
                        "OldPass#2026",
                        "NewPass#2026"),
                jwtAuthentication(),
                new org.springframework.mock.web.MockHttpServletRequest());

        ArgumentCaptor<ChangePasswordCommand> captor =
                ArgumentCaptor.forClass(ChangePasswordCommand.class);
        verify(authService).changePassword(captor.capture());
        assertEquals(1L, captor.getValue().userId());
    }

    private String registerJson() {
        return """
                {
                  "username":"student01",
                  "password":"StrongPass#2026",
                  "realName":"张同学",
                  "email":"student@example.com",
                  "emailCode":"123456",
                  "captchaChallengeId":"captcha-id",
                  "captchaAnswer":"7",
                  "phone":"13800000000",
                  "studentNo":"20240001",
                  "classId":3,
                  "education":"本科",
                  "graduationYear":2028,
                  "skills":"Java",
                  "jobIntention":"后端开发",
                  "roleCode":"COLLEGE_ADMIN",
                  "roleId":3
                }
                """;
    }

    private UsernamePasswordAuthenticationToken jwtAuthentication() {
        JwtPrincipal principal = new JwtPrincipal(
                1L,
                "student01",
                "STUDENT",
                List.of("STUDENT"),
                "session-jti");
        return new UsernamePasswordAuthenticationToken(principal, null, List.of());
    }
}

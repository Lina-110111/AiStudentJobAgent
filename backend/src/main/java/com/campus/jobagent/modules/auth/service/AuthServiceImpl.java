package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.dto.ChangePasswordCommand;
import com.campus.jobagent.modules.auth.dto.LoginCommand;
import com.campus.jobagent.modules.auth.enums.CaptchaScene;
import com.campus.jobagent.modules.auth.enums.LoginFailureReason;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.vo.AuthCredentials;
import com.campus.jobagent.modules.auth.vo.LoginResultView;
import com.campus.jobagent.modules.user.enums.RoleCode;
import com.campus.jobagent.modules.user.mapper.SysUserMapper;
import com.campus.jobagent.modules.user.service.RolePermissionQueryService;
import com.campus.jobagent.security.JwtTokenProvider;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthServiceImpl implements AuthService {

    private final CaptchaService captchaService;
    private final AuthCredentialService credentialService;
    private final PasswordService passwordService;
    private final RolePermissionQueryService rolePermissionQueryService;
    private final LoginAttemptService loginAttemptService;
    private final AuthLoginLogService loginLogService;
    private final JwtTokenProvider jwtTokenProvider;
    private final HmacSha256Service hmacSha256Service;
    private final LoginSuccessService loginSuccessService;
    private final TokenSessionService tokenSessionService;
    private final SysUserMapper userMapper;
    private final Clock clock;

    public AuthServiceImpl(
            CaptchaService captchaService,
            AuthCredentialService credentialService,
            PasswordService passwordService,
            RolePermissionQueryService rolePermissionQueryService,
            LoginAttemptService loginAttemptService,
            AuthLoginLogService loginLogService,
            JwtTokenProvider jwtTokenProvider,
            HmacSha256Service hmacSha256Service,
            LoginSuccessService loginSuccessService,
            TokenSessionService tokenSessionService,
            SysUserMapper userMapper,
            @Qualifier("authClock") Clock clock) {
        this.captchaService = captchaService;
        this.credentialService = credentialService;
        this.passwordService = passwordService;
        this.rolePermissionQueryService = rolePermissionQueryService;
        this.loginAttemptService = loginAttemptService;
        this.loginLogService = loginLogService;
        this.jwtTokenProvider = jwtTokenProvider;
        this.hmacSha256Service = hmacSha256Service;
        this.loginSuccessService = loginSuccessService;
        this.tokenSessionService = tokenSessionService;
        this.userMapper = userMapper;
        this.clock = clock;
    }

    @Override
    public LoginResultView login(LoginCommand command) {
        validateLoginCommand(command);
        String account = command.account().trim();
        String clientIp = trimToNull(command.clientIp());
        String userAgent = trimToNull(command.userAgent());

        try {
            captchaService.verify(
                    command.captchaChallengeId(),
                    CaptchaScene.LOGIN,
                    command.captchaAnswer());
        } catch (BizException exception) {
            loginLogService.recordFailure(
                    null,
                    account,
                    LoginFailureReason.CAPTCHA_INVALID,
                    clientIp,
                    userAgent);
            throw exception;
        }

        try {
            loginAttemptService.assertAllowed(account, clientIp);
        } catch (BizException exception) {
            loginLogService.recordFailure(
                    null,
                    account,
                    LoginFailureReason.ACCOUNT_LOCKED,
                    clientIp,
                    userAgent);
            throw exception;
        }

        Optional<AuthCredentials> credentialsOptional =
                credentialService.findByLoginAccount(account);
        if (credentialsOptional.isEmpty()) {
            failLogin(
                    null,
                    account,
                    LoginFailureReason.INVALID_CREDENTIALS,
                    clientIp,
                    userAgent);
        }

        AuthCredentials credentials = credentialsOptional.orElseThrow();
        if (!Integer.valueOf(1).equals(credentials.status())) {
            failLogin(
                    credentials.userId(),
                    account,
                    LoginFailureReason.ACCOUNT_DISABLED,
                    clientIp,
                    userAgent);
        }

        List<String> roles = rolePermissionQueryService
                .findRoleCodesByUserId(credentials.userId())
                .stream()
                .distinct()
                .toList();
        if (roles.isEmpty()) {
            failLogin(
                    credentials.userId(),
                    account,
                    LoginFailureReason.ROLE_NOT_ASSIGNED,
                    clientIp,
                    userAgent);
        }
        if (roles.contains(RoleCode.STUDENT.name())
                && credentials.emailVerifiedAt() == null) {
            failLogin(
                    credentials.userId(),
                    account,
                    LoginFailureReason.EMAIL_NOT_VERIFIED,
                    clientIp,
                    userAgent);
        }

        if (!passwordService.matches(command.password(), credentials.passwordHash())) {
            failLogin(
                    credentials.userId(),
                    account,
                    LoginFailureReason.INVALID_CREDENTIALS,
                    clientIp,
                    userAgent);
        }

        String jti = UUID.randomUUID().toString();
        String accessToken = jwtTokenProvider.generateTokenWithJti(
                credentials.userId(),
                credentials.username(),
                roles,
                jti);
        Claims claims = jwtTokenProvider.parseClaims(accessToken);
        LocalDateTime issuedAt = LocalDateTime.ofInstant(
                claims.getIssuedAt().toInstant(),
                clock.getZone());
        LocalDateTime expiresAt = LocalDateTime.ofInstant(
                claims.getExpiration().toInstant(),
                clock.getZone());
        long expiresIn = Math.max(
                0,
                Duration.between(issuedAt, expiresAt).toSeconds());

        return loginSuccessService.complete(
                credentials,
                roles,
                accessToken,
                hmacSha256Service.hash(jti),
                issuedAt,
                expiresAt,
                expiresIn,
                clientIp,
                userAgent);
    }

    @Override
    @Transactional
    public void logout(String jti, Long userId, String clientIp, String userAgent) {
        if (!StringUtils.hasText(jti)
                || jti.length() > 128
                || userId == null
                || userId <= 0) {
            return;
        }
        tokenSessionService.revokeByJtiHash(
                hmacSha256Service.hash(jti),
                "LOGOUT",
                userId,
                trimToNull(clientIp),
                trimToNull(userAgent));
    }

    @Override
    @Transactional
    public void changePassword(ChangePasswordCommand command) {
        if (command == null
                || command.userId() == null
                || command.userId() <= 0
                || !StringUtils.hasText(command.oldPassword())
                || !StringUtils.hasText(command.newPassword())) {
            throw new BizException(ResultCode.PARAM_INVALID, "密码修改参数不完整");
        }

        AuthCredentials credentials = credentialService.findById(command.userId())
                .orElseThrow(() -> new BizException(
                        ResultCode.UNAUTHORIZED,
                        "用户不存在或登录状态无效"));
        if (!passwordService.matches(command.oldPassword(), credentials.passwordHash())) {
            throw new BizException(ResultCode.UNAUTHORIZED, "旧密码错误");
        }
        if (command.oldPassword().equals(command.newPassword())
                || passwordService.matches(
                        command.newPassword(), credentials.passwordHash())) {
            throw new BizException(ResultCode.PARAM_INVALID, "新密码不能与旧密码相同");
        }

        String newHash;
        try {
            newHash = passwordService.encode(command.newPassword());
        } catch (IllegalArgumentException exception) {
            throw new BizException(ResultCode.PARAM_INVALID, exception.getMessage());
        }

        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
        int updated = userMapper.updatePassword(command.userId(), newHash, now);
        if (updated != 1) {
            throw new BizException(ResultCode.CONFLICT, "密码更新失败，请稍后重试");
        }
        tokenSessionService.revokeAllByUserId(
                command.userId(),
                "PASSWORD_CHANGED",
                command.userId(),
                trimToNull(command.clientIp()),
                trimToNull(command.userAgent()));
    }

    private void failLogin(
            Long userId,
            String account,
            LoginFailureReason reason,
            String clientIp,
            String userAgent) {
        loginAttemptService.recordFailure(account, clientIp);
        loginLogService.recordFailure(
                userId,
                account,
                reason,
                clientIp,
                userAgent);
        throw new BizException(
                ResultCode.UNAUTHORIZED,
                "账号或密码错误");
    }

    private void validateLoginCommand(LoginCommand command) {
        if (command == null
                || !StringUtils.hasText(command.account())
                || command.account().trim().length() > 100
                || !StringUtils.hasText(command.password())
                || !StringUtils.hasText(command.captchaChallengeId())
                || !StringUtils.hasText(command.captchaAnswer())) {
            throw new BizException(
                    ResultCode.PARAM_INVALID,
                    "账号、密码或验证码不能为空");
        }
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}

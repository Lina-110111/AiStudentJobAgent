package com.campus.jobagent.modules.auth.controller;

import com.campus.jobagent.common.api.Result;
import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.redis.RedisCacheKeys;
import com.campus.jobagent.common.redis.RedisRateLimiter;
import com.campus.jobagent.modules.auth.dto.CaptchaRequest;
import com.campus.jobagent.modules.auth.dto.ChangePasswordCommand;
import com.campus.jobagent.modules.auth.dto.ChangePasswordRequest;
import com.campus.jobagent.modules.auth.dto.EmailCodeRequest;
import com.campus.jobagent.modules.auth.dto.LoginCommand;
import com.campus.jobagent.modules.auth.dto.LoginRequest;
import com.campus.jobagent.modules.auth.dto.RegisterCommand;
import com.campus.jobagent.modules.auth.dto.RegisterRequest;
import com.campus.jobagent.modules.auth.enums.CaptchaScene;
import com.campus.jobagent.modules.auth.enums.EmailCodePurpose;
import com.campus.jobagent.modules.auth.service.AuthService;
import com.campus.jobagent.modules.auth.service.CaptchaService;
import com.campus.jobagent.modules.auth.service.CurrentUserService;
import com.campus.jobagent.modules.auth.service.EmailCodeService;
import com.campus.jobagent.modules.auth.service.StudentRegistrationService;
import com.campus.jobagent.modules.auth.vo.CaptchaChallengeView;
import com.campus.jobagent.modules.auth.vo.CurrentUserView;
import com.campus.jobagent.modules.auth.vo.EmailCodeIssueResult;
import com.campus.jobagent.modules.auth.vo.LoginResultView;
import com.campus.jobagent.modules.auth.vo.RegisterResultView;
import com.campus.jobagent.security.JwtPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final Duration RATE_LIMIT_WINDOW = Duration.ofMinutes(1);
    private static final int CAPTCHA_MAX_ATTEMPTS = 10;
    private static final int EMAIL_CODE_MAX_ATTEMPTS = 5;
    private static final int REGISTER_MAX_ATTEMPTS = 10;
    private static final int LOGIN_MAX_ATTEMPTS = 20;

    private final CaptchaService captchaService;
    private final EmailCodeService emailCodeService;
    private final StudentRegistrationService registrationService;
    private final AuthService authService;
    private final CurrentUserService currentUserService;
    private final RedisRateLimiter rateLimiter;

    public AuthController(
            CaptchaService captchaService,
            EmailCodeService emailCodeService,
            StudentRegistrationService registrationService,
            AuthService authService,
            CurrentUserService currentUserService,
            RedisRateLimiter rateLimiter) {
        this.captchaService = captchaService;
        this.emailCodeService = emailCodeService;
        this.registrationService = registrationService;
        this.authService = authService;
        this.currentUserService = currentUserService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/captcha")   //生成图形验证码
    public Result<CaptchaChallengeView> captcha(
            @Valid @RequestBody CaptchaRequest request,
            HttpServletRequest servletRequest) {
        String clientIp = clientIp(servletRequest);
        rateLimiter.checkAllowed(
                RedisCacheKeys.rateLimit("captcha", clientIp),
                CAPTCHA_MAX_ATTEMPTS, RATE_LIMIT_WINDOW);
        return Result.ok(captchaService.createChallenge(
                request.scene(),
                request.type(),
                clientIp));
    }

    @PostMapping("/email-code")   //发送邮箱验证码
    public Result<EmailCodeIssueResult> emailCode(
            @Valid @RequestBody EmailCodeRequest request,
            HttpServletRequest servletRequest) {
        String clientIp = clientIp(servletRequest);
        rateLimiter.checkAllowed(
                RedisCacheKeys.rateLimit("email-code", clientIp),
                EMAIL_CODE_MAX_ATTEMPTS, RATE_LIMIT_WINDOW);
        if (!EmailCodePurpose.REGISTER.equals(request.purpose())) {
            throw new BizException(
                    ResultCode.PARAM_INVALID,
                    "当前公开接口仅支持注册邮箱验证码");
        }
        captchaService.verify(
                request.captchaChallengeId(),
                CaptchaScene.EMAIL_CODE,
                request.captchaAnswer());
        return Result.ok(emailCodeService.issue(
                request.email(),
                null,
                EmailCodePurpose.REGISTER,
                clientIp));
    }

    @PostMapping("/register")   //注册
    public Result<RegisterResultView> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest servletRequest) {
        String clientIp = clientIp(servletRequest);
        rateLimiter.checkAllowed(
                RedisCacheKeys.rateLimit("register", clientIp),
                REGISTER_MAX_ATTEMPTS, RATE_LIMIT_WINDOW);
        return Result.ok(registrationService.register(toRegisterCommand(
                request,
                clientIp,
                userAgent(servletRequest))));
    }

    @PostMapping("/login")
    public Result<LoginResultView> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest) {
        String clientIp = clientIp(servletRequest);
        rateLimiter.checkAllowed(
                RedisCacheKeys.rateLimit("login", clientIp),
                LOGIN_MAX_ATTEMPTS, RATE_LIMIT_WINDOW);
        return Result.ok(authService.login(new LoginCommand(
                request.account(),
                request.password(),
                request.captchaChallengeId(),
                request.captchaAnswer(),
                clientIp,
                userAgent(servletRequest))));
    }

    @PostMapping("/logout")
    public Result<Void> logout(
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        authService.logout(
                principal.jti(),
                principal.userId(),
                clientIp(servletRequest),
                userAgent(servletRequest));
        return Result.ok("退出登录成功", null);
    }

    @GetMapping("/me")
    public Result<CurrentUserView> currentUser(Authentication authentication) {
        JwtPrincipal principal = requirePrincipal(authentication);
        return Result.ok(currentUserService.getCurrentUser(principal.userId()));
    }

    @PutMapping("/password")   //改密，校验旧密码
    public Result<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        JwtPrincipal principal = requirePrincipal(authentication);
        authService.changePassword(new ChangePasswordCommand(
                principal.userId(),
                request.oldPassword(),
                request.newPassword(),
                clientIp(servletRequest),
                userAgent(servletRequest)));
        return Result.ok("密码修改成功，请重新登录", null);
    }

    private RegisterCommand toRegisterCommand(
            RegisterRequest request,
            String clientIp,
            String userAgent) {
        return new RegisterCommand(
                request.username(),
                request.password(),
                request.realName(),
                request.email(),
                request.emailCode(),
                request.captchaChallengeId(),
                request.captchaAnswer(),
                request.phone(),
                request.studentNo(),
                request.classId(),
                request.education(),
                request.graduationYear(),
                request.skills(),
                request.jobIntention(),
                clientIp,
                userAgent);
    }

    private JwtPrincipal requirePrincipal(Authentication authentication) {
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof JwtPrincipal principal
                && principal.userId() != null
                && StringUtils.hasText(principal.jti())) {
            return principal;
        }
        throw new BizException(ResultCode.UNAUTHORIZED);
    }

    private String clientIp(HttpServletRequest request) {
        return request.getRemoteAddr();
    }

    private String userAgent(HttpServletRequest request) {
        String value = request.getHeader(HttpHeaders.USER_AGENT);
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= 500 ? trimmed : trimmed.substring(0, 500);
    }
}

package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.vo.AuthCredentials;
import com.campus.jobagent.modules.auth.vo.LoginResultView;
import com.campus.jobagent.modules.auth.vo.LoginUserView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class LoginSuccessService {

    private final LoginAttemptService loginAttemptService;
    private final TokenSessionService tokenSessionService;
    private final AuthLoginLogService loginLogService;

    public LoginSuccessService(
            LoginAttemptService loginAttemptService,
            TokenSessionService tokenSessionService,
            AuthLoginLogService loginLogService) {
        this.loginAttemptService = loginAttemptService;
        this.tokenSessionService = tokenSessionService;
        this.loginLogService = loginLogService;
    }

    @Transactional
    public LoginResultView complete(
            AuthCredentials credentials,
            List<String> roles,
            String accessToken,
            String jtiHash,
            LocalDateTime issuedAt,
            LocalDateTime expiresAt,
            long expiresIn,
            String clientIp,
            String userAgent) {
        loginAttemptService.resetAccount(credentials.username());
        tokenSessionService.createSession(
                jtiHash,
                credentials.userId(),
                issuedAt,
                expiresAt,
                clientIp,
                userAgent);
        loginLogService.recordSuccess(
                credentials.userId(),
                credentials.username(),
                clientIp,
                userAgent);
        return new LoginResultView(
                accessToken,
                "Bearer",
                expiresIn,
                new LoginUserView(
                        credentials.userId(),
                        credentials.username(),
                        credentials.realName(),
                        credentials.email(),
                        credentials.mustChangePassword()),
                roles);
    }
}

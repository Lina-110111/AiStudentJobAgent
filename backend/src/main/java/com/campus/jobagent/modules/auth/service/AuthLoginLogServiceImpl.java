package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.entity.AuthLoginLog;
import com.campus.jobagent.modules.auth.enums.LoginFailureReason;
import com.campus.jobagent.modules.auth.enums.LoginResult;
import com.campus.jobagent.modules.auth.mapper.AuthLoginLogMapper;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Service
public class AuthLoginLogServiceImpl implements AuthLoginLogService {

    private final AuthLoginLogMapper loginLogMapper;
    private final HmacSha256Service hmacSha256Service;
    private final Clock clock;

    public AuthLoginLogServiceImpl(
            AuthLoginLogMapper loginLogMapper,
            HmacSha256Service hmacSha256Service,
            @Qualifier("authClock") Clock clock) {
        this.loginLogMapper = loginLogMapper;
        this.hmacSha256Service = hmacSha256Service;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void recordSuccess(
            Long userId,
            String account,
            String ipAddress,
            String userAgent) {
        write(userId, account, LoginResult.SUCCESS, null, ipAddress, userAgent);
    }

    @Override
    @Transactional
    public void recordFailure(
            Long userId,
            String account,
            LoginFailureReason reason,
            String ipAddress,
            String userAgent) {
        if (reason == null) {
            throw new IllegalArgumentException("登录失败原因不能为空");
        }
        write(userId, account, LoginResult.FAILURE, reason, ipAddress, userAgent);
    }

    private void write(
            Long userId,
            String account,
            LoginResult result,
            LoginFailureReason reason,
            String ipAddress,
            String userAgent) {
        if (!StringUtils.hasText(account)) {
            throw new IllegalArgumentException("登录账号不能为空");
        }
        AuthLoginLog log = new AuthLoginLog();
        log.setUserId(userId);
        log.setAccountHash(hmacSha256Service.hash(
                account.trim().toLowerCase(Locale.ROOT)));
        log.setResult(result.name());
        log.setFailureReason(reason == null ? null : reason.name());
        log.setIpAddress(limit(ipAddress, 45));
        log.setUserAgent(limit(userAgent, 500));
        log.setCreatedAt(LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS));
        loginLogMapper.insert(log);
    }

    private String limit(String value, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}

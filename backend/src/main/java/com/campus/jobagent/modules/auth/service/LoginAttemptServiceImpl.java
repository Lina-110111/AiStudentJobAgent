package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.entity.AuthLoginLimit;
import com.campus.jobagent.modules.auth.enums.LoginSubjectType;
import com.campus.jobagent.modules.auth.mapper.AuthLoginLimitMapper;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Service
public class LoginAttemptServiceImpl implements LoginAttemptService {

    private static final int ACCOUNT_MAX_FAILURES = 5;
    private static final int IP_MAX_FAILURES = 10;
    private static final Duration FAILURE_WINDOW = Duration.ofMinutes(15);
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final AuthLoginLimitMapper loginLimitMapper;
    private final HmacSha256Service hmacSha256Service;
    private final Clock clock;

    public LoginAttemptServiceImpl(
            AuthLoginLimitMapper loginLimitMapper,
            HmacSha256Service hmacSha256Service,
            @Qualifier("authClock") Clock clock) {
        this.loginLimitMapper = loginLimitMapper;
        this.hmacSha256Service = hmacSha256Service;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void assertAllowed(String account, String clientIp) {
        LocalDateTime now = now();
        lockSubject(
                LoginSubjectType.USERNAME,
                subjectHash(account, "账号"),
                now);
        if (StringUtils.hasText(clientIp)) {
            lockSubject(
                    LoginSubjectType.IP,
                    subjectHash(clientIp, "客户端 IP"),
                    now);
        }
    }

    @Override
    @Transactional
    public void recordFailure(String account, String clientIp) {
        LocalDateTime now = now();
        recordSubjectFailure(
                LoginSubjectType.USERNAME,
                subjectHash(account, "账号"),
                ACCOUNT_MAX_FAILURES,
                now);
        if (StringUtils.hasText(clientIp)) {
            recordSubjectFailure(
                    LoginSubjectType.IP,
                    subjectHash(clientIp, "客户端 IP"),
                    IP_MAX_FAILURES,
                    now);
        }
    }

    @Override
    @Transactional
    public void resetAccount(String account) {
        loginLimitMapper.resetSubject(
                LoginSubjectType.USERNAME.name(),
                subjectHash(account, "账号"),
                now());
    }

    private void lockSubject(
            LoginSubjectType type,
            String hash,
            LocalDateTime now) {
        loginLimitMapper.ensureSubjectRow(type.name(), hash, now);
        AuthLoginLimit row = loginLimitMapper.findBySubjectForUpdate(type.name(), hash);
        if (row != null
                && row.getLockedUntil() != null
                && row.getLockedUntil().isAfter(now)) {
            throw new BizException(
                    ResultCode.CONFLICT,
                    "登录尝试次数过多，请稍后重试");
        }
    }

    private void recordSubjectFailure(
            LoginSubjectType type,
            String hash,
            int maxFailures,
            LocalDateTime now) {
        loginLimitMapper.ensureSubjectRow(type.name(), hash, now);
        AuthLoginLimit row = loginLimitMapper.findBySubjectForUpdate(type.name(), hash);
        if (row == null) {
            throw new IllegalStateException("登录限制记录创建失败");
        }

        LocalDateTime windowCutoff = now.minus(FAILURE_WINDOW);
        boolean resetWindow = row.getWindowStartedAt() == null
                || !row.getWindowStartedAt().isAfter(windowCutoff);
        int currentCount = resetWindow || row.getFailureCount() == null
                ? 0
                : row.getFailureCount();
        int nextCount = currentCount + 1;
        LocalDateTime windowStartedAt = resetWindow ? now : row.getWindowStartedAt();
        LocalDateTime lockedUntil = nextCount >= maxFailures
                ? now.plus(LOCK_DURATION)
                : null;

        loginLimitMapper.updateFailureState(
                row.getId(),
                nextCount,
                windowStartedAt,
                now,
                lockedUntil);
    }

    private String subjectHash(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(fieldName + "不能为空");
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > 320) {
            throw new IllegalArgumentException(fieldName + "长度超过限制");
        }
        return hmacSha256Service.hash(normalized);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
    }
}

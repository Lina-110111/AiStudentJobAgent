package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.common.redis.RedisCacheKeys;
import com.campus.jobagent.common.redis.RedisCacheService;
import com.campus.jobagent.common.redis.auth.EmailCodeCredential;
import com.campus.jobagent.modules.auth.entity.AuthEmailCode;
import com.campus.jobagent.modules.auth.enums.EmailCodePurpose;
import com.campus.jobagent.modules.auth.mail.EmailCodeMessage;
import com.campus.jobagent.modules.auth.mail.EmailCodeSender;
import com.campus.jobagent.modules.auth.mapper.AuthEmailCodeMapper;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.vo.EmailCodeIssueResult;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class EmailCodeServiceImpl implements EmailCodeService {

    private static final int CODE_EXPIRE_MINUTES = 5;
    private static final int RESEND_INTERVAL_SECONDS = 60;
    private static final int MAX_EMAIL_SENDS_PER_HOUR = 5;
    private static final int MAX_IP_SENDS_PER_HOUR = 20;
    private static final int MAX_ATTEMPTS = 5;
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@"
                    + "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?"
                    + "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$");

    private final AuthEmailCodeMapper emailCodeMapper;
    private final HmacSha256Service hmacSha256Service;
    private final EmailCodeSender emailCodeSender;
    private final RedisCacheService cacheService;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public EmailCodeServiceImpl(
            AuthEmailCodeMapper emailCodeMapper,
            HmacSha256Service hmacSha256Service,
            EmailCodeSender emailCodeSender,
            RedisCacheService cacheService,
            @Qualifier("authClock") Clock clock) {
        this.emailCodeMapper = emailCodeMapper;
        this.hmacSha256Service = hmacSha256Service;
        this.emailCodeSender = emailCodeSender;
        this.cacheService = cacheService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public EmailCodeIssueResult issue(
            String email,
            Long userId,
            EmailCodePurpose purpose,
            String requesterIp) {
        String normalizedEmail = normalizeEmail(email);
        if (purpose == null) {
            throw new IllegalArgumentException("邮箱验证码用途不能为空");
        }

        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
        String emailHash = hmacSha256Service.hash(normalizedEmail);
        enforceSendFrequency(emailHash, purpose, requesterIp, now);

        String code = generateCode();
        LocalDateTime expiresAt = now.plusMinutes(CODE_EXPIRE_MINUTES);
        AuthEmailCode entity = new AuthEmailCode();
        entity.setEmailHash(emailHash);
        entity.setUserId(userId);
        entity.setPurpose(purpose.name());
        entity.setCodeHash(hmacSha256Service.hash(code));
        entity.setAttemptCount(0);
        entity.setMaxAttempts(MAX_ATTEMPTS);
        entity.setRequesterIpHash(hashNullable(requesterIp));
        entity.setSentAt(now);
        entity.setExpiresAt(expiresAt);
        entity.setCreatedAt(now);
        emailCodeMapper.insert(entity);

        EmailCodeCredential credential = new EmailCodeCredential(
                emailHash, userId, purpose.name(), entity.getCodeHash(),
                0, MAX_ATTEMPTS,
                now.atZone(clock.getZone()).toInstant().toEpochMilli(),
                expiresAt.atZone(clock.getZone()).toInstant().toEpochMilli(), false);
        cacheService.put(RedisCacheKeys.emailCode(emailHash, purpose.name()),
                credential, Duration.ofMinutes(CODE_EXPIRE_MINUTES));

        emailCodeSender.send(new EmailCodeMessage(
                normalizedEmail,
                purpose,
                code,
                expiresAt));

        return new EmailCodeIssueResult(
                entity.getId(),
                expiresAt,
                RESEND_INTERVAL_SECONDS);
    }

    @Override
    @Transactional
    public void verify(String email, EmailCodePurpose purpose, String code) {
        String normalizedEmail = normalizeEmail(email);
        if (purpose == null || !StringUtils.hasText(code) || code.length() > 16) {
            throw invalidCode();
        }

        String emailHash = hmacSha256Service.hash(normalizedEmail);
        String redisKey = RedisCacheKeys.emailCode(emailHash, purpose.name());
        EmailCodeCredential credential =
                cacheService.get(redisKey, EmailCodeCredential.class);
        if (credential != null) {
            verifyViaRedis(redisKey, credential, purpose, code);
            return;
        }

        AuthEmailCode entity =
                emailCodeMapper.findLatestUsable(emailHash, purpose.name());
        LocalDateTime now = LocalDateTime.now(clock);
        if (entity == null
                || entity.getExpiresAt() == null
                || !entity.getExpiresAt().isAfter(now)
                || entity.getConsumedAt() != null
                || attemptCount(entity) >= maxAttempts(entity)) {
            throw invalidCode();
        }
        if (!purpose.name().equals(entity.getPurpose())) {
            throw new BizException(ResultCode.PARAM_INVALID, "邮箱验证码用途不匹配");
        }

        boolean correct = hmacSha256Service.matches(code.trim(), entity.getCodeHash());
        int updated = emailCodeMapper.recordAttempt(entity.getId(), correct);
        if (updated != 1) {
            throw invalidCode();
        }
        if (!correct) {
            throw new BizException(ResultCode.PARAM_INVALID, "邮箱验证码错误");
        }
    }

    private void verifyViaRedis(String redisKey, EmailCodeCredential credential,
                                EmailCodePurpose purpose, String code) {
        long nowMillis = clock.millis();
        if (credential.isConsumed()
                || credential.getExpiresAtEpochMillis() <= nowMillis
                || credential.getAttemptCount() >= credential.getMaxAttempts()) {
            throw invalidCode();
        }
        if (!purpose.name().equals(credential.getPurpose())) {
            throw new BizException(ResultCode.PARAM_INVALID, "邮箱验证码用途不匹配");
        }

        boolean correct = hmacSha256Service.matches(code.trim(), credential.getCodeHash());
        if (correct) {
            cacheService.evict(redisKey);
            return;
        }

        int nextAttempt = credential.getAttemptCount() + 1;
        long remainingMillis = credential.getExpiresAtEpochMillis() - nowMillis;
        if (nextAttempt >= credential.getMaxAttempts() || remainingMillis <= 0) {
            cacheService.evict(redisKey);
        } else {
            credential.setAttemptCount(nextAttempt);
            cacheService.put(redisKey, credential, Duration.ofMillis(remainingMillis));
        }
        throw new BizException(ResultCode.PARAM_INVALID, "邮箱验证码错误");
    }

    private void enforceSendFrequency(
            String emailHash,
            EmailCodePurpose purpose,
            String requesterIp,
            LocalDateTime now) {
        AuthEmailCode latest = emailCodeMapper.findLatestByEmailAndPurpose(
                emailHash, purpose.name());
        if (latest != null && latest.getSentAt() != null) {
            long seconds = Duration.between(latest.getSentAt(), now).toSeconds();
            if (seconds >= 0 && seconds < RESEND_INTERVAL_SECONDS) {
                throw new BizException(
                        ResultCode.CONFLICT,
                        "验证码发送过于频繁，请稍后再试");
            }
        }

        LocalDateTime oneHourAgo = now.minusHours(1);
        if (emailCodeMapper.countSentByEmailSince(emailHash, purpose.name(), oneHourAgo)
                >= MAX_EMAIL_SENDS_PER_HOUR) {
            throw new BizException(
                    ResultCode.CONFLICT,
                    "该邮箱发送验证码次数过多，请稍后再试");
        }

        String ipHash = hashNullable(requesterIp);
        if (ipHash != null
                && emailCodeMapper.countSentByRequesterIpSince(ipHash, oneHourAgo)
                >= MAX_IP_SENDS_PER_HOUR) {
            throw new BizException(
                    ResultCode.CONFLICT,
                    "当前网络发送验证码次数过多，请稍后再试");
        }
    }

    private String generateCode() {
        return String.format(Locale.ROOT, "%06d", secureRandom.nextInt(1_000_000));
    }

    private String normalizeEmail(String email) {
        if (!StringUtils.hasText(email)) {
            throw new IllegalArgumentException("邮箱不能为空");
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > 100 || !EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("邮箱格式不正确");
        }
        return normalized;
    }

    private String hashNullable(String value) {
        return StringUtils.hasText(value) ? hmacSha256Service.hash(value.trim()) : null;
    }

    private int attemptCount(AuthEmailCode entity) {
        return entity.getAttemptCount() == null ? 0 : entity.getAttemptCount();
    }

    private int maxAttempts(AuthEmailCode entity) {
        return entity.getMaxAttempts() == null ? MAX_ATTEMPTS : entity.getMaxAttempts();
    }

    private BizException invalidCode() {
        return new BizException(ResultCode.CONFLICT, "邮箱验证码无效、已过期或已使用");
    }
}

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

/**
 * 邮箱验证码服务：注册时验证邮箱真实性，也可用于其他需要邮箱确认的场景。
 *
 * <p>安全设计：</p>
 * <ul>
 *   <li>6 位数字码由 SecureRandom 生成，5 分钟有效，最多尝试 5 次；</li>
 *   <li>验证码与邮箱都只存 HMAC 摘要，Redis 和数据库都不保留明文；</li>
 *   <li>发送频率三重限制：60 秒重发间隔、单邮箱每小时 5 次、单 IP 每小时 20 次；</li>
 *   <li>验证成功后立即失效，不能重复使用。</li>
 * </ul>
 */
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

    public EmailCodeServiceImpl(     //在验证码入库、写入 Redis 之后触发发送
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

    /**
     * 生成并发送邮箱验证码。
     *
     * <p>流程：校验邮箱格式 → 发送频率限制 → 生成验证码 → 写库与 Redis → 调用邮件发送器。
     * 未配置 SMTP 时发送器会按配置降级，不会伪造发送成功。</p>
     *
     * @param email       目标邮箱
     * @param userId      关联用户 ID，注册阶段可为空
     * @param purpose     验证码用途，校验时会核对，防止跨用途使用
     * @param requesterIp 请求方 IP，用于频率限制和审计
     * @return 记录 ID、过期时间与重发间隔秒数
     * @throws BizException 触发发送频率限制时抛出
     */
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

    /**
     * 校验邮箱验证码：优先走 Redis，缓存未命中时回源数据库。
     *
     * @param email   邮箱
     * @param purpose 验证码用途
     * @param code    用户输入的验证码
     * @throws BizException 验证码无效、过期、已使用、用途不匹配或答案错误时抛出
     */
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

        // 缓存未命中：回源数据库，检查过期、已消费和尝试次数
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
        // 条件更新记录尝试与消费状态，返回 0 表示已被并发请求处理
        int updated = emailCodeMapper.recordAttempt(entity.getId(), correct);
        if (updated != 1) {
            throw invalidCode();
        }
        if (!correct) {
            throw new BizException(ResultCode.PARAM_INVALID, "邮箱验证码错误");
        }
    }

    /**
     * 走 Redis 的校验路径：成功立即删除凭证，失败累加尝试次数。
     *
     * <p>达到最大次数或已过期时也删除凭证，让该验证码彻底失效。</p>
     *
     * @param redisKey   缓存键
     * @param credential 缓存中的验证码凭证
     * @param purpose    验证码用途
     * @param code       用户输入
     */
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

    /**
     * 发送频率限制：重发间隔 + 邮箱小时配额 + IP 小时配额。
     *
     * @param emailHash   邮箱摘要
     * @param purpose     验证码用途
     * @param requesterIp 请求方 IP
     * @param now         当前时间
     * @throws BizException 任一限制被触发时抛出
     */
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

    /** 生成 6 位数字验证码，不足 6 位前面补零 */
    private String generateCode() {
        return String.format(Locale.ROOT, "%06d", secureRandom.nextInt(1_000_000));
    }

    /**
     * 邮箱归一化：去空白、转小写并校验格式。
     *
     * @param email 原始邮箱
     * @return 归一化后的邮箱
     * @throws IllegalArgumentException 为空、超长或格式不正确时抛出
     */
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

    /** 对可能为空的值计算摘要，空值返回 null */
    private String hashNullable(String value) {
        return StringUtils.hasText(value) ? hmacSha256Service.hash(value.trim()) : null;
    }

    /** 读取已尝试次数，兼容历史数据中的 null */
    private int attemptCount(AuthEmailCode entity) {
        return entity.getAttemptCount() == null ? 0 : entity.getAttemptCount();
    }

    /** 读取允许的最大尝试次数，缺省为 5 次 */
    private int maxAttempts(AuthEmailCode entity) {
        return entity.getMaxAttempts() == null ? MAX_ATTEMPTS : entity.getMaxAttempts();
    }

    /** 验证码不可用时的统一异常，不区分具体原因，减少被探测的信息 */
    private BizException invalidCode() {
        return new BizException(ResultCode.CONFLICT, "邮箱验证码无效、已过期或已使用");
    }
}

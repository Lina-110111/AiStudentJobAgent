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

/**
 * 登录失败限制服务：防止暴力破解密码。
 *
 * <p>采用「账号 + IP」双维度、固定时间窗口计数：</p>
 * <ul>
 *   <li>同一账号 15 分钟内失败 5 次，锁定 15 分钟；</li>
 *   <li>同一 IP 15 分钟内失败 10 次，同样锁定，防止换账号撞库；</li>
 *   <li>登录成功后调用 resetAccount 清零账号维度计数。</li>
 * </ul>
 *
 * <p>账号和 IP 只存 HMAC 摘要，不在限制表中保留明文。</p>
 */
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

    /**
     * 登录前的准入检查：账号或 IP 处于锁定期就直接拒绝。
     *
     * @param account  登录账号
     * @param clientIp 客户端 IP，可为空；为空时只检查账号维度
     * @throws BizException 任一维度仍在锁定期时抛出
     */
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

    /**
     * 记录一次登录失败，分别累加账号与 IP 两个维度的失败计数，达到阈值即锁定。
     *
     * @param account  登录账号
     * @param clientIp 客户端 IP，可为空
     */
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

    /**
     * 登录成功后重置账号维度的失败计数，避免正常用户被历史失败影响。
     *
     * @param account 登录账号
     */
    @Override
    @Transactional
    public void resetAccount(String account) {
        loginLimitMapper.resetSubject(
                LoginSubjectType.USERNAME.name(),
                subjectHash(account, "账号"),
                now());
    }

    /**
     * 检查单个维度是否被锁定。
     *
     * <p>先确保记录存在，再使用行锁读取，防止并发请求同时通过检查。</p>
     *
     * @param type 维度类型：USERNAME 或 IP
     * @param hash 该维度标识的摘要
     * @param now  当前时间
     * @throws BizException 锁定截止时间晚于当前时间时抛出
     */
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

    /**
     * 累加单个维度的失败次数，并在达到阈值时写入锁定截止时间。
     *
     * <p>窗口已过 15 分钟则重新计数；未超窗口则在原计数上累加。</p>
     *
     * @param maxFailures 该维度允许的最大失败次数
     */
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

    /**
     * 把账号或 IP 归一化后计算摘要，作为限制记录的唯一标识。
     *
     * @param value     原始账号或 IP
     * @param fieldName 字段名，用于异常提示
     * @return HMAC-SHA256 摘要
     * @throws IllegalArgumentException 值为空或超过 320 字符时抛出
     */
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

    /** 取当前时间并截断到毫秒，保证与数据库时间精度一致 */
    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
    }
}

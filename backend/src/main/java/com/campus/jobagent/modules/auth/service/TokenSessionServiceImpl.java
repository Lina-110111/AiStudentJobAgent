package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.entity.AuthOperationLog;
import com.campus.jobagent.modules.auth.entity.AuthTokenSession;
import com.campus.jobagent.modules.auth.mapper.AuthOperationLogMapper;
import com.campus.jobagent.modules.auth.mapper.AuthTokenSessionMapper;
import com.campus.jobagent.modules.auth.vo.TokenSessionView;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * TokenSession 登录会话服务：JWT 之外的服务端会话记录。
 *
 * <p>JWT 本身是无状态的，签出去就收不回来；引入 TokenSession 后，
 * 系统可以在退出登录、修改密码、账号存在风险时主动让令牌失效。</p>
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li>会话与 JWT 通过 jti 的 HMAC 摘要关联，库里不存原始令牌；</li>
 *   <li>撤销是写库操作，下一次请求校验时立即生效；</li>
 *   <li>所有撤销动作都会写审计日志，便于追踪。</li>
 * </ul>
 */
@Service
public class TokenSessionServiceImpl implements TokenSessionService {

    /** jti 摘要必须是 64 位十六进制字符串（SHA-256/HMAC-SHA256 的输出格式） */
    private static final Pattern HASH_PATTERN = Pattern.compile("^[0-9a-fA-F]{64}$");

    private final AuthTokenSessionMapper tokenSessionMapper;
    private final AuthOperationLogMapper operationLogMapper;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public TokenSessionServiceImpl(
            AuthTokenSessionMapper tokenSessionMapper,
            AuthOperationLogMapper operationLogMapper,
            ObjectMapper objectMapper,
            @Qualifier("authClock") Clock clock) {
        this.tokenSessionMapper = tokenSessionMapper;
        this.operationLogMapper = operationLogMapper;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    /**
     * 按 jti 摘要查询当前仍有效的会话（未撤销且未过期）。
     *
     * @param jtiHash JWT 中 jti 的 HMAC-SHA256 摘要
     * @return 有效会话；格式非法或会话不存在时返回 Optional.empty()
     */
    @Override
    @Transactional(readOnly = true)
    public Optional<TokenSessionView> findActiveByJtiHash(String jtiHash) {
        if (!validHash(jtiHash)) {
            return Optional.empty();
        }
        return Optional.ofNullable(tokenSessionMapper.findActiveByJtiHash(jtiHash))
                .map(this::toView);
    }

    /**
     * 登录成功后创建会话，与签发的 JWT 一一对应。
     *
     * @param jtiHash   令牌 jti 的摘要
     * @param userId    登录用户 ID
     * @param issuedAt  签发时间
     * @param expiresAt 过期时间，必须晚于签发时间
     * @param clientIp  登录 IP，用于审计
     * @param userAgent 客户端标识，用于审计
     * @return 新建会话的视图
     * @throws IllegalArgumentException 摘要格式、用户 ID 或有效期不合法时抛出
     */
    @Override
    @Transactional
    public TokenSessionView createSession(
            String jtiHash,
            Long userId,
            LocalDateTime issuedAt,
            LocalDateTime expiresAt,
            String clientIp,
            String userAgent) {
        if (!validHash(jtiHash)) {
            throw new IllegalArgumentException("JWT ID 哈希格式不正确");
        }
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("会话用户 ID 不能为空");
        }
        if (issuedAt == null || expiresAt == null || !expiresAt.isAfter(issuedAt)) {
            throw new IllegalArgumentException("会话有效期不正确");
        }

        AuthTokenSession session = new AuthTokenSession();
        session.setJtiHash(jtiHash);
        session.setUserId(userId);
        session.setIssuedAt(issuedAt);
        session.setExpiresAt(expiresAt);
        session.setClientIp(limit(clientIp, 45));
        session.setUserAgent(limit(userAgent, 500));
        session.setCreatedAt(issuedAt);
        session.setUpdatedAt(issuedAt);
        tokenSessionMapper.insert(session);
        return toView(session);
    }

    /**
     * 撤销单个会话：退出登录、修改密码后调用，撤销后对应 JWT 立即不可用。
     *
     * @param jtiHash        会话对应的 jti 摘要
     * @param reason         撤销原因，写入审计日志
     * @param operatorUserId 操作人 ID，用于审计，不能为空
     * @param ipAddress      操作来源 IP
     * @param userAgent      客户端标识
     * @return 实际撤销的会话数量（0 表示会话不存在或摘要格式非法）
     */
    @Override
    @Transactional
    public int revokeByJtiHash(
            String jtiHash,
            String reason,
            Long operatorUserId,
            String ipAddress,
            String userAgent) {
        requireOperator(operatorUserId);
        if (!validHash(jtiHash)) {
            return 0;
        }
        AuthTokenSession session = tokenSessionMapper.findByJtiHash(jtiHash);
        if (session == null) {
            return 0;
        }

        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
        int updated = tokenSessionMapper.revokeById(
                session.getId(), now, normalizeReason(reason));
        if (updated > 0) {
            recordAudit(
                    operatorUserId,
                    "TOKEN_SESSION_REVOKED",
                    "AUTH_TOKEN_SESSION",
                    session.getId(),
                    Map.of("reason", normalizeReason(reason)),
                    ipAddress,
                    userAgent,
                    now);
        }
        return updated;
    }

    /**
     * 撤销某用户的全部会话：修改密码、账号禁用或发现风险时，强制所有设备下线。
     *
     * @param userId         目标用户 ID
     * @param reason         撤销原因
     * @param operatorUserId 操作人 ID，用于审计
     * @param ipAddress      操作来源 IP
     * @param userAgent      客户端标识
     * @return 被撤销的会话数量
     */
    @Override
    @Transactional
    public int revokeAllByUserId(
            Long userId,
            String reason,
            Long operatorUserId,
            String ipAddress,
            String userAgent) {
        requireOperator(operatorUserId);
        if (userId == null || userId <= 0) {
            return 0;
        }

        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
        String safeReason = normalizeReason(reason);
        int updated = tokenSessionMapper.revokeAllByUserId(userId, now, safeReason);
        if (updated > 0) {
            recordAudit(
                    operatorUserId,
                    "ALL_USER_SESSIONS_REVOKED",
                    "USER",
                    userId,
                    Map.of("reason", safeReason, "revokedCount", updated),
                    ipAddress,
                    userAgent,
                    now);
        }
        return updated;
    }

    /**
     * 写认证操作审计日志，记录谁在什么时间对什么对象做了什么操作。
     *
     * @param details 附加上下文（如撤销原因、数量），序列化为 JSON
     */
    private void recordAudit(
            Long operatorUserId,
            String operationType,
            String targetType,
            Long targetId,
            Map<String, Object> details,
            String ipAddress,
            String userAgent,
            LocalDateTime now) {
        AuthOperationLog log = new AuthOperationLog();
        log.setOperatorUserId(operatorUserId);
        log.setOperationType(operationType);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetailJson(toJson(details));
        log.setIpAddress(limit(ipAddress, 45));
        log.setUserAgent(limit(userAgent, 500));
        log.setCreatedAt(now);
        operationLogMapper.insert(log);
    }

    /** 把会话实体转换为对外视图，避免把内部字段直接暴露给上层 */
    private TokenSessionView toView(AuthTokenSession session) {
        return new TokenSessionView(
                session.getId(),
                session.getUserId(),
                session.getIssuedAt(),
                session.getExpiresAt(),
                session.getRevokedAt());
    }

    /** 校验摘要格式，非法输入直接拦截，避免无意义的数据库查询 */
    private boolean validHash(String hash) {
        return StringUtils.hasText(hash) && HASH_PATTERN.matcher(hash).matches();
    }

    /** 审计必须有操作人，否则无法追责 */
    private void requireOperator(Long operatorUserId) {
        if (operatorUserId == null || operatorUserId <= 0) {
            throw new IllegalArgumentException("审计操作人不能为空");
        }
    }

    /** 撤销原因为空时使用默认值，并限制长度防止撑爆字段 */
    private String normalizeReason(String reason) {
        return limit(StringUtils.hasText(reason) ? reason.trim() : "SESSION_REVOKED", 100);
    }

    /** 统一截断外部输入（IP、User-Agent 等），与数据库字段长度对齐 */
    private String limit(String value, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }

    /** 审计详情序列化为 JSON 字符串 */
    private String toJson(Map<String, Object> details) {
        try {
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("审计日志序列化失败", exception);
        }
    }
}

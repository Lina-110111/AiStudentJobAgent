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

@Service
public class TokenSessionServiceImpl implements TokenSessionService {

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

    @Override
    @Transactional(readOnly = true)
    public Optional<TokenSessionView> findActiveByJtiHash(String jtiHash) {
        if (!validHash(jtiHash)) {
            return Optional.empty();
        }
        return Optional.ofNullable(tokenSessionMapper.findActiveByJtiHash(jtiHash))
                .map(this::toView);
    }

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

    private TokenSessionView toView(AuthTokenSession session) {
        return new TokenSessionView(
                session.getId(),
                session.getUserId(),
                session.getIssuedAt(),
                session.getExpiresAt(),
                session.getRevokedAt());
    }

    private boolean validHash(String hash) {
        return StringUtils.hasText(hash) && HASH_PATTERN.matcher(hash).matches();
    }

    private void requireOperator(Long operatorUserId) {
        if (operatorUserId == null || operatorUserId <= 0) {
            throw new IllegalArgumentException("审计操作人不能为空");
        }
    }

    private String normalizeReason(String reason) {
        return limit(StringUtils.hasText(reason) ? reason.trim() : "SESSION_REVOKED", 100);
    }

    private String limit(String value, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }

    private String toJson(Map<String, Object> details) {
        try {
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("审计日志序列化失败", exception);
        }
    }
}

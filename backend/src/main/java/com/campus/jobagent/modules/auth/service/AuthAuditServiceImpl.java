package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.entity.AuthOperationLog;
import com.campus.jobagent.modules.auth.mapper.AuthOperationLogMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AuthAuditServiceImpl implements AuthAuditService {

    private static final int MAX_DETAIL_LENGTH = 8000;
    private static final List<String> SENSITIVE_KEY_PARTS = List.of(
            "password",
            "token",
            "secret",
            "jwt",
            "jti",
            "hmac",
            "captcha",
            "emailcode",
            "verificationcode",
            "authorization");

    private final AuthOperationLogMapper operationLogMapper;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public AuthAuditServiceImpl(
            AuthOperationLogMapper operationLogMapper,
            ObjectMapper objectMapper,
            @Qualifier("authClock") Clock clock) {
        this.operationLogMapper = operationLogMapper;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void record(
            Long operatorUserId,
            String operationType,
            String targetType,
            Long targetId,
            Map<String, Object> details,
            String ipAddress,
            String userAgent) {
        if (operatorUserId == null || operatorUserId <= 0) {
            throw new IllegalArgumentException("审计操作人不能为空");
        }
        if (!StringUtils.hasText(operationType)
                || !StringUtils.hasText(targetType)
                || targetId == null) {
            throw new IllegalArgumentException("审计目标信息不完整");
        }

        AuthOperationLog log = new AuthOperationLog();
        log.setOperatorUserId(operatorUserId);
        log.setOperationType(limit(operationType.trim(), 50));
        log.setTargetType(limit(targetType.trim(), 50));
        log.setTargetId(targetId);
        log.setDetailJson(serialize(details));
        log.setIpAddress(limit(ipAddress, 45));
        log.setUserAgent(limit(userAgent, 500));
        log.setCreatedAt(LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS));
        operationLogMapper.insert(log);
    }

    private String serialize(Map<String, Object> details) {
        try {
            String json = objectMapper.writeValueAsString(
                    sanitizeMap(details == null ? Map.of() : details));
            if (json.length() > MAX_DETAIL_LENGTH) {
                return objectMapper.writeValueAsString(
                        Map.of("truncated", true, "summary", "审计详情过长，已截断"));
            }
            return json;
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("审计日志序列化失败", exception);
        }
    }

    private Map<String, Object> sanitizeMap(Map<String, Object> source) {
        Map<String, Object> sanitized = new LinkedHashMap<>();
        source.forEach((key, value) -> {
            String safeKey = StringUtils.hasText(key) ? key : "unknown";
            if (isSensitiveKey(safeKey)) {
                sanitized.put(safeKey, "[REDACTED]");
            } else {
                sanitized.put(safeKey, sanitizeValue(value));
            }
        });
        return sanitized;
    }

    private Object sanitizeValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> nested = new LinkedHashMap<>();
            map.forEach((key, nestedValue) -> {
                String safeKey = String.valueOf(key);
                nested.put(safeKey, isSensitiveKey(safeKey)
                        ? "[REDACTED]"
                        : sanitizeValue(nestedValue));
            });
            return nested;
        }
        if (value instanceof Collection<?> collection) {
            return collection.stream().map(this::sanitizeValue).toList();
        }
        return value;
    }

    private boolean isSensitiveKey(String key) {
        String normalized = key.toLowerCase(Locale.ROOT).replace("_", "");
        return SENSITIVE_KEY_PARTS.stream().anyMatch(normalized::contains);
    }

    private String limit(String value, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}

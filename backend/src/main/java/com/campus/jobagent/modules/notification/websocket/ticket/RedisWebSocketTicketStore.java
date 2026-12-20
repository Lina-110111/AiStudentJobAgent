package com.campus.jobagent.modules.notification.websocket.ticket;

import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.Optional;

/**
 * 使用现有 Redis 连接的票据存储。
 *
 * <p>消费使用单 Key {@code GETDEL}，不会采用独立的 GET + DEL。Redis 连接或命令失败时
 * 抛出不可用异常，由调用方 fail-closed。</p>
 */
@Component
public class RedisWebSocketTicketStore implements WebSocketTicketStore {

    static final String KEY_PREFIX = "jobagent:ws-ticket:v1:";

    private final StringRedisTemplate redisTemplate;

    public RedisWebSocketTicketStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean save(String ticketIdHash, WebSocketTicketRecord record, Duration ttl) {
        try {
            Boolean saved = redisTemplate.opsForValue()
                    .setIfAbsent(key(ticketIdHash), record.encode(), ttl);
            return Boolean.TRUE.equals(saved);
        } catch (DataAccessException exception) {
            throw new WebSocketTicketUnavailableException("WebSocket 票据存储不可用", exception);
        }
    }

    @Override
    public Optional<WebSocketTicketRecord> consume(String ticketIdHash) {
        try {
            ValueOperations<String, String> operations = redisTemplate.opsForValue();
            String value = operations.getAndDelete(key(ticketIdHash));
            return WebSocketTicketRecord.decode(value);
        } catch (DataAccessException exception) {
            throw new WebSocketTicketUnavailableException("WebSocket 票据存储不可用", exception);
        }
    }

    private String key(String ticketIdHash) {
        if (!StringUtils.hasText(ticketIdHash)) {
            throw new IllegalArgumentException("票据摘要不能为空");
        }
        return KEY_PREFIX + ticketIdHash;
    }
}

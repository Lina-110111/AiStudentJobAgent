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

    /** 统一的缓存键前缀，按 ticketId 的 HMAC 摘要索引，Redis 中不出现原始票据 */
    static final String KEY_PREFIX = "jobagent:ws-ticket:v1:";

    private final StringRedisTemplate redisTemplate;

    public RedisWebSocketTicketStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 保存票据绑定关系，键不存在才写入（SET NX + TTL）。
     *
     * <p>NX 保证不会覆盖已有票据；TTL 与票据有效期一致，到期自动清理。</p>
     *
     * @param ticketIdHash 票据 ID 摘要
     * @param record       绑定的会话与用途信息
     * @param ttl          存活时间
     * @return 写入成功返回 true；键已存在返回 false，由调用方重新生成 ID
     * @throws WebSocketTicketUnavailableException Redis 不可用时抛出
     */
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

    /**
     * 原子消费票据：GETDEL 一条命令完成读取与删除。
     *
     * <p>这是「一次性」的关键：如果用 GET 再 DEL，两个并发握手可能同时读到票据，
     * 造成同一张票被使用两次；GETDEL 保证只有第一个请求能拿到值。</p>
     *
     * @param ticketIdHash 票据 ID 摘要
     * @return 票据记录；已被消费或不存在时返回 Optional.empty
     * @throws WebSocketTicketUnavailableException Redis 不可用时抛出，握手按 503 处理
     */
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

    /** 拼接缓存键，并拒绝空摘要，防止误操作前缀下的其他键 */
    private String key(String ticketIdHash) {
        if (!StringUtils.hasText(ticketIdHash)) {
            throw new IllegalArgumentException("票据摘要不能为空");
        }
        return KEY_PREFIX + ticketIdHash;
    }
}

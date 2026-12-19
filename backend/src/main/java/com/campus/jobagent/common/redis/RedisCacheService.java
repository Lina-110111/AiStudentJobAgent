package com.campus.jobagent.common.redis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 旁路缓存门面。MySQL 仍是唯一业务主数据源，Redis 仅作为只读缓存：
 * <ul>
 *     <li>Redis 不可用时所有操作降级，读取直接回源数据库，不阻断主流程；</li>
 *     <li>TTL 增加随机抖动，避免同一批缓存同时过期引发雪崩；</li>
 *     <li>空结果短 TTL 占位，防止恶意反复查询不存在的数据穿透到数据库；</li>
 *     <li>缓存未命中回填时使用短互斥锁，降低热点 key 并发击穿风险。</li>
 * </ul>
 */
@Service
public class RedisCacheService {

    private static final Logger log = LoggerFactory.getLogger(RedisCacheService.class);

    private static final Duration DEFAULT_TTL = Duration.ofMinutes(30);
    private static final Duration NULL_PLACEHOLDER_TTL = Duration.ofMinutes(1);
    private static final long JITTER_PERCENT = 20;
    private static final Duration LOCK_TTL = Duration.ofSeconds(10);
    private static final String NULL_PLACEHOLDER = "@@NULL@@";

    private final RedisTemplate<String, Object> redisTemplate;
    private final SecureRandom random = new SecureRandom();

    public RedisCacheService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 读取缓存；未命中或 Redis 不可用时返回 null，由调用方回源。
     */
    public <T> T get(String key, Class<T> type) {
        try {
            Object value = redisTemplate.opsForValue().get(key);
            if (value == null || NULL_PLACEHOLDER.equals(value)) {
                return null;
            }
            return type.cast(value);
        } catch (Exception exception) {
            log.warn("Redis 读取失败，回源数据库: key={}, err={}", key, exception.getMessage());
            return null;
        }
    }

    public void put(String key, Object value) {
        put(key, value, DEFAULT_TTL);
    }

    public void put(String key, Object value, Duration ttl) {
        try {
            Duration effective = ttl == null ? DEFAULT_TTL : ttl;
            if (value == null) {
                redisTemplate.opsForValue().set(key, NULL_PLACEHOLDER, NULL_PLACEHOLDER_TTL);
            } else {
                redisTemplate.opsForValue().set(key, value, withJitter(effective));
            }
        } catch (Exception exception) {
            log.warn("Redis 写入失败，已降级: key={}, err={}", key, exception.getMessage());
        }
    }

    /**
     * 缓存读取 + 回源回填的模板方法：命中直接返回，未命中执行 loader 并回填。
     */
    public <T> T getOrLoad(String key, Class<T> type, Supplier<T> loader, Duration ttl) {
        T cached = get(key, type);
        if (cached != null) {
            return cached;
        }
        String lockKey = key + ":lock";
        boolean locked = tryLock(lockKey);
        try {
            T loaded = loader.get();
            put(key, loaded, ttl);
            return loaded;
        } finally {
            if (locked) {
                unlock(lockKey);
            }
        }
    }

    public void evict(String key) {
        try {
            redisTemplate.delete(key);
        } catch (Exception exception) {
            log.warn("Redis 清除失败，已忽略: key={}, err={}", key, exception.getMessage());
        }
    }

    /**
     * 按前缀清除缓存（演示与小规模数据使用；生产环境建议改为 SCAN 迭代）。
     */
    public void evictByPrefix(String prefix) {
        try {
            Set<String> keys = redisTemplate.keys(prefix);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        } catch (Exception exception) {
            log.warn("Redis 按前缀清除失败，已忽略: prefix={}, err={}", prefix, exception.getMessage());
        }
    }

    private boolean tryLock(String key) {
        try {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, "1", LOCK_TTL);
            return Boolean.TRUE.equals(acquired);
        } catch (Exception exception) {
            log.warn("Redis 加锁失败，按无锁处理: key={}, err={}", key, exception.getMessage());
            return true;
        }
    }

    private void unlock(String key) {
        try {
            redisTemplate.delete(key);
        } catch (Exception exception) {
            log.warn("Redis 释放锁失败，已忽略: key={}, err={}", key, exception.getMessage());
        }
    }

    private Duration withJitter(Duration base) {
        long millis = base.toMillis();
        double spread = JITTER_PERCENT / 100.0;
        double factor = 1 + (random.nextDouble() * 2 - 1) * spread;
        long jittered = Math.round(millis * factor);
        return Duration.ofMillis(Math.max(60_000, jittered));
    }
}

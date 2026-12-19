package com.campus.jobagent.common.redis;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

/**
 * 基于 Redis 固定窗口的分布式限流。Redis 不可用时按放行处理（fail-open），
 * 避免缓存故障导致登录等公开接口整体不可用。
 */
@Service
public class RedisRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RedisRateLimiter.class);

    private static final String LUA_SCRIPT =
            "local count = redis.call('INCR', KEYS[1])\n"
                    + "if count == 1 then\n"
                    + "  redis.call('EXPIRE', KEYS[1], ARGV[2])\n"
                    + "end\n"
                    + "if count > tonumber(ARGV[1]) then\n"
                    + "  return 0\n"
                    + "end\n"
                    + "return 1";

    private final RedisTemplate<String, Object> redisTemplate;
    private final DefaultRedisScript<Long> rateLimitScript;

    public RedisRateLimiter(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.rateLimitScript = new DefaultRedisScript<>();
        this.rateLimitScript.setScriptText(LUA_SCRIPT);
        this.rateLimitScript.setResultType(Long.class);
    }

    /**
     * 判断窗口内是否还可放行。
     *
     * @param key          限流维度 key（接口 + 主体）
     * @param maxAttempts 窗口内最大请求次数
     * @param window       统计窗口
     * @return true 放行；false 超过阈值
     */
    public boolean isAllowed(String key, int maxAttempts, Duration window) {
        try {
            Long result = redisTemplate.execute(
                    rateLimitScript,
                    List.of(key),
                    maxAttempts,
                    window.getSeconds());
            return result == null || result == 1L;
        } catch (Exception exception) {
            log.warn("Redis 限流判断失败，按放行处理: key={}, err={}", key, exception.getMessage());
            return true;
        }
    }

    /**
     * 超限直接抛出 429 业务异常。
     */
    public void checkAllowed(String key, int maxAttempts, Duration window) {
        if (!isAllowed(key, maxAttempts, window)) {
            throw new BizException(ResultCode.RATE_LIMITED);
        }
    }
}

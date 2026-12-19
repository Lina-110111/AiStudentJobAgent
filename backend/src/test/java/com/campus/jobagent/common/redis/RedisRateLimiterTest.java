package com.campus.jobagent.common.redis;

import com.campus.jobagent.common.api.ResultCode;
import com.campus.jobagent.common.exception.BizException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisRateLimiterTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    private RedisRateLimiter limiter;

    @Test
    void allowedWhenScriptReturnsOne() {
        limiter = new RedisRateLimiter(redisTemplate);
        when(redisTemplate.execute(any(DefaultRedisScript.class), anyList(), any(Object[].class))).thenReturn(1L);

        assertTrue(limiter.isAllowed("login:127.0.0.1", 20, Duration.ofMinutes(1)));
    }

    @Test
    void rejectedWhenScriptReturnsZero() {
        limiter = new RedisRateLimiter(redisTemplate);
        when(redisTemplate.execute(any(DefaultRedisScript.class), anyList(), any(Object[].class))).thenReturn(0L);

        assertFalse(limiter.isAllowed("login:127.0.0.1", 20, Duration.ofMinutes(1)));
    }

    @Test
    void failOpenWhenRedisDown() {
        limiter = new RedisRateLimiter(redisTemplate);
        when(redisTemplate.execute(any(DefaultRedisScript.class), anyList(), any(Object[].class)))
                .thenThrow(new RedisSystemException("redis down", null));

        assertTrue(limiter.isAllowed("login:127.0.0.1", 20, Duration.ofMinutes(1)));
    }

    @Test
    void checkAllowedThrowsRateLimitedWhenExceeded() {
        limiter = new RedisRateLimiter(redisTemplate);
        when(redisTemplate.execute(any(DefaultRedisScript.class), anyList(), any(Object[].class))).thenReturn(0L);

        BizException exception = assertThrows(BizException.class,
                () -> limiter.checkAllowed("login:127.0.0.1", 20, Duration.ofMinutes(1)));
        assertEquals(ResultCode.RATE_LIMITED, exception.getResultCode());
    }
}

package com.campus.jobagent.common.redis;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisCacheServiceTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOps;

    private RedisCacheService cacheService;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOps);
        cacheService = new RedisCacheService(redisTemplate);
    }

    @Test
    void getReturnsCachedValue() {
        when(valueOps.get("dict:runtime:user_status")).thenReturn("cached");

        assertEquals("cached", cacheService.get("dict:runtime:user_status", String.class));
    }

    @Test
    void getReturnsNullOnRedisFailure() {
        when(valueOps.get("k")).thenThrow(new RedisSystemException("redis down", null));

        assertNull(cacheService.get("k", String.class));
    }

    @Test
    void getOrLoadFillsBackOnCacheMiss() {
        when(valueOps.get("k")).thenReturn(null);
        AtomicInteger loaderCalls = new AtomicInteger();

        String result = cacheService.getOrLoad("k", String.class,
                () -> {
                    loaderCalls.incrementAndGet();
                    return "loaded";
                }, Duration.ofMinutes(5));

        assertEquals("loaded", result);
        assertEquals(1, loaderCalls.get());
        verify(valueOps).set(eq("k"), eq("loaded"), any(Duration.class));
    }

    @Test
    void getOrLoadUsesCacheHitAndDoesNotReload() {
        when(valueOps.get("k")).thenReturn("cached");

        String result = cacheService.getOrLoad("k", String.class, () -> "loaded", Duration.ofMinutes(5));

        assertEquals("cached", result);
        verify(valueOps, never()).set(anyString(), any(), any(Duration.class));
    }

    @Test
    void evictDelegatesToTemplate() {
        cacheService.evict("k");

        verify(redisTemplate).delete("k");
    }
}

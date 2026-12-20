package com.campus.jobagent.modules.notification.websocket.ticket;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisWebSocketTicketStoreTest {

    private static final String TICKET_HASH = "7".repeat(64);
    private static final WebSocketTicketRecord RECORD =
            new WebSocketTicketRecord(
                    TICKET_HASH,
                    11L,
                    7L,
                    "9".repeat(64),
                    WebSocketTicketPurpose.NOTIFICATION,
                    1_800_000_060L);

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private RedisWebSocketTicketStore store;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        store = new RedisWebSocketTicketStore(redisTemplate);
    }

    @Test
    void saveUsesSetIfAbsentWithTtlAndDoesNotStoreRawTicket() {
        when(valueOperations.setIfAbsent(anyString(), anyString(), eq(Duration.ofSeconds(60))))
                .thenReturn(true);

        assertTrue(store.save(TICKET_HASH, RECORD, Duration.ofSeconds(60)));

        verify(valueOperations).setIfAbsent(
                eq(RedisWebSocketTicketStore.KEY_PREFIX + TICKET_HASH),
                eq(RECORD.encode()),
                eq(Duration.ofSeconds(60)));
    }

    @Test
    void consumeUsesSingleGetDeleteCommand() {
        when(valueOperations.getAndDelete(
                RedisWebSocketTicketStore.KEY_PREFIX + TICKET_HASH))
                .thenReturn(RECORD.encode());

        Optional<WebSocketTicketRecord> consumed = store.consume(TICKET_HASH);

        assertEquals(Optional.of(RECORD), consumed);
        verify(valueOperations).getAndDelete(
                RedisWebSocketTicketStore.KEY_PREFIX + TICKET_HASH);
        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    void redisFailureIsReportedAsUnavailableInsteadOfMissingTicket() {
        when(valueOperations.getAndDelete(anyString()))
                .thenThrow(new RedisConnectionFailureException("redis unavailable"));

        assertThrows(WebSocketTicketUnavailableException.class,
                () -> store.consume(TICKET_HASH));
    }
}

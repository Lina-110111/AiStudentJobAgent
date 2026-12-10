package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.auth.config.AuthSecurityProperties;
import com.campus.jobagent.modules.auth.entity.AuthLoginLimit;
import com.campus.jobagent.modules.auth.mapper.AuthLoginLimitMapper;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class LoginAttemptServiceImplTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-10T02:00:00Z"),
            ZoneId.of("Asia/Shanghai"));

    @Mock
    private AuthLoginLimitMapper loginLimitMapper;

    private LoginAttemptServiceImpl service;
    private final Map<String, AuthLoginLimit> rows = new HashMap<>();
    private final AtomicLong nextId = new AtomicLong(1);

    @BeforeEach
    void setUp() {
        HmacSha256Service hmacService = new HmacSha256Service(properties());
        service = new LoginAttemptServiceImpl(loginLimitMapper, hmacService, CLOCK);
        rows.clear();
        nextId.set(1);

        lenient().when(loginLimitMapper.ensureSubjectRow(
                anyString(), anyString(), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    String key = key(invocation.getArgument(0), invocation.getArgument(1));
                    if (!rows.containsKey(key)) {
                        AuthLoginLimit created = new AuthLoginLimit();
                        created.setId(nextId.getAndIncrement());
                        created.setSubjectType(invocation.getArgument(0));
                        created.setSubjectHash(invocation.getArgument(1));
                        created.setFailureCount(0);
                        created.setWindowStartedAt(invocation.getArgument(2));
                        created.setLastFailedAt(invocation.getArgument(2));
                        rows.put(key, created);
                    }
                    return 1;
                });
        lenient().when(loginLimitMapper.findBySubjectForUpdate(anyString(), anyString()))
                .thenAnswer(invocation -> rows.get(
                        key(invocation.getArgument(0), invocation.getArgument(1))));
        lenient().when(loginLimitMapper.updateFailureState(
                anyLong(),
                anyInt(),
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                any()))
                .thenAnswer(invocation -> {
                    AuthLoginLimit current = rows.values().stream()
                            .filter(item -> item.getId().equals(invocation.getArgument(0)))
                            .findFirst()
                            .orElseThrow();
                    current.setFailureCount(invocation.getArgument(1));
                    current.setWindowStartedAt(invocation.getArgument(2));
                    current.setLastFailedAt(invocation.getArgument(3));
                    current.setLockedUntil(invocation.getArgument(4));
                    return 1;
                });
        lenient().when(loginLimitMapper.resetSubject(
                anyString(), anyString(), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    AuthLoginLimit current = rows.get(
                            key(invocation.getArgument(0), invocation.getArgument(1)));
                    if (current != null) {
                        current.setFailureCount(0);
                        current.setLockedUntil(null);
                        current.setWindowStartedAt(invocation.getArgument(2));
                        current.setLastFailedAt(invocation.getArgument(2));
                    }
                    return 1;
                });
    }

    @Test
    void locksAccountAfterFiveFailures() {
        for (int attempt = 0; attempt < 5; attempt++) {
            service.recordFailure("student01", null);
        }

        AuthLoginLimit accountRow = rows.values().stream().findFirst().orElseThrow();
        assertEquals(5, accountRow.getFailureCount());
        assertTrue(accountRow.getLockedUntil().isAfter(LocalDateTime.now(CLOCK)));
        assertThrows(BizException.class,
                () -> service.assertAllowed("student01", null));
    }

    @Test
    void successfulLoginResetsAccountFailureState() {
        for (int attempt = 0; attempt < 3; attempt++) {
            service.recordFailure("student01", null);
        }

        service.resetAccount("student01");

        assertEquals(0, rows.values().stream().findFirst().orElseThrow().getFailureCount());
        service.assertAllowed("student01", null);
    }

    @Test
    void locksIpIndependentlyAcrossDifferentAccounts() {
        for (int attempt = 0; attempt < 10; attempt++) {
            service.recordFailure("student" + attempt, "10.0.0.8");
        }

        assertThrows(BizException.class,
                () -> service.assertAllowed("new-account", "10.0.0.8"));
    }

    private String key(String type, String hash) {
        return type + ":" + hash;
    }

    private AuthSecurityProperties properties() {
        AuthSecurityProperties properties = new AuthSecurityProperties();
        properties.setHmacSecret(
                "test-hmac-secret-with-at-least-32-bytes-123456");
        return properties;
    }
}

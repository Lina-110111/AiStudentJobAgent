package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.entity.AuthOperationLog;
import com.campus.jobagent.modules.auth.mapper.AuthOperationLogMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuthAuditServiceImplTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-10T05:00:00Z"),
            ZoneId.of("Asia/Shanghai"));

    @Mock
    private AuthOperationLogMapper operationLogMapper;

    private AuthAuditServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AuthAuditServiceImpl(
                operationLogMapper,
                new ObjectMapper(),
                CLOCK);
    }

    @Test
    void sensitiveValuesAreRedactedRecursively() {
        service.record(
                1L,
                "USER_UPDATED",
                "USER",
                2L,
                Map.of(
                        "password", "plain-password",
                        "accessToken", "jwt-value",
                        "nested", Map.of(
                                "emailCode", "123456",
                                "roleCode", "STUDENT")),
                "127.0.0.1",
                "test-agent");

        ArgumentCaptor<AuthOperationLog> captor =
                ArgumentCaptor.forClass(AuthOperationLog.class);
        verify(operationLogMapper).insert(captor.capture());
        String detail = captor.getValue().getDetailJson();
        assertFalse(detail.contains("plain-password"));
        assertFalse(detail.contains("jwt-value"));
        assertFalse(detail.contains("123456"));
        assertTrue(detail.contains("[REDACTED]"));
        assertTrue(detail.contains("STUDENT"));
    }

    @Test
    void longAuditDetailsAreReplacedWithSafeSummary() {
        String longValue = "x".repeat(9000);

        service.record(
                1L,
                "USER_UPDATED",
                "USER",
                2L,
                Map.of("changedFields", List.of(longValue)),
                null,
                null);

        ArgumentCaptor<AuthOperationLog> captor =
                ArgumentCaptor.forClass(AuthOperationLog.class);
        verify(operationLogMapper).insert(captor.capture());
        assertTrue(captor.getValue().getDetailJson().contains("truncated"));
    }
}

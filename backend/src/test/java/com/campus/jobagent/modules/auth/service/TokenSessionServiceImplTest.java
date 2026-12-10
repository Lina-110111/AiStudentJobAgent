package com.campus.jobagent.modules.auth.service;

import com.campus.jobagent.modules.auth.entity.AuthOperationLog;
import com.campus.jobagent.modules.auth.entity.AuthTokenSession;
import com.campus.jobagent.modules.auth.mapper.AuthOperationLogMapper;
import com.campus.jobagent.modules.auth.mapper.AuthTokenSessionMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenSessionServiceImplTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-12-10T02:00:00Z"),
            ZoneId.of("Asia/Shanghai"));
    private static final String JTI_HASH = "a".repeat(64);

    @Mock
    private AuthTokenSessionMapper tokenSessionMapper;

    @Mock
    private AuthOperationLogMapper operationLogMapper;

    private TokenSessionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new TokenSessionServiceImpl(
                tokenSessionMapper,
                operationLogMapper,
                new ObjectMapper(),
                CLOCK);
    }

    @Test
    void revokesSessionAndAuditsWithoutPersistingJtiHash() {
        AuthTokenSession session = new AuthTokenSession();
        session.setId(10L);
        session.setUserId(2L);
        session.setJtiHash(JTI_HASH);
        session.setIssuedAt(LocalDateTime.now(CLOCK).minusMinutes(5));
        session.setExpiresAt(LocalDateTime.now(CLOCK).plusMinutes(25));
        when(tokenSessionMapper.findByJtiHash(JTI_HASH)).thenReturn(session);
        when(tokenSessionMapper.revokeById(
                eq(10L), org.mockito.ArgumentMatchers.any(), anyString())).thenReturn(1);

        int updated = service.revokeByJtiHash(
                JTI_HASH, "LOGOUT", 2L, "127.0.0.1", "test-agent");

        assertEquals(1, updated);
        ArgumentCaptor<AuthOperationLog> captor =
                ArgumentCaptor.forClass(AuthOperationLog.class);
        verify(operationLogMapper).insert(captor.capture());
        assertFalse(captor.getValue().getDetailJson().contains(JTI_HASH));
        assertEquals("TOKEN_SESSION_REVOKED", captor.getValue().getOperationType());
    }
}

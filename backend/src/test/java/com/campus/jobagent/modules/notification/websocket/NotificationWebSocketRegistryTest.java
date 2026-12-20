package com.campus.jobagent.modules.notification.websocket;

import com.campus.jobagent.modules.notification.websocket.ticket.WebSocketTicketPurpose;
import com.campus.jobagent.security.AuthenticatedLoginSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationWebSocketRegistryTest {

    private static final WebSocketConnectionIdentity IDENTITY =
            new WebSocketConnectionIdentity(
                    7L,
                    11L,
                    "a".repeat(64),
                    WebSocketTicketPurpose.NOTIFICATION);

    @Mock
    private NotificationWebSocketSessionGuard guard;
    @Mock
    private WebSocketSession session;

    private NotificationWebSocketRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new NotificationWebSocketRegistry(guard);
        lenient().when(session.getId()).thenReturn("session-1");
        lenient().when(session.isOpen()).thenReturn(true);
    }

    @Test
    void pushRevalidatesAndDeliversToCurrentSession() throws Exception {
        when(guard.validate(IDENTITY))
                .thenReturn(Optional.of(authenticatedSession()));
        registry.register(IDENTITY, session);

        assertEquals(1, registry.sendToUser(7L, "payload"));

        ArgumentCaptor<TextMessage> message = ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(message.capture());
        assertEquals("payload", message.getValue().getPayload());
        assertEquals(1, registry.localConnectionCount());
    }

    @Test
    void invalidSessionCannotReceiveNewPush() throws Exception {
        when(guard.validate(IDENTITY)).thenReturn(Optional.empty());
        registry.register(IDENTITY, session);

        assertEquals(0, registry.sendToUser(7L, "payload"));

        verify(session, never()).sendMessage(any(TextMessage.class));
        verify(session).close(any(CloseStatus.class));
        assertEquals(0, registry.localConnectionCount());
    }

    @Test
    void serverRevalidationClosesRevokedSessionWithoutClientPing() throws Exception {
        when(guard.validate(IDENTITY))
                .thenReturn(Optional.of(authenticatedSession()))
                .thenReturn(Optional.empty());
        registry.register(IDENTITY, session);

        assertTrue(registry.revalidate(session));
        assertEquals(1, registry.revalidateAll());

        verify(session).close(any(CloseStatus.class));
        assertFalse(registry.revalidate(session));
        assertEquals(0, registry.localConnectionCount());

        registry.remove(session);
        registry.remove(session);
        assertEquals(0, registry.localConnectionCount());
    }

    @Test
    void failedSendRemovesConnectionAndRepeatedCloseIsIdempotent() throws Exception {
        when(guard.validate(IDENTITY))
                .thenReturn(Optional.of(authenticatedSession()));
        doThrow(new java.io.IOException("closed")).when(session).sendMessage(any(TextMessage.class));
        registry.register(IDENTITY, session);

        assertFalse(registry.send(session, "payload"));
        assertEquals(0, registry.localConnectionCount());
        registry.remove(session);
    }

    @Test
    void twoInstancesObserveRevocationThroughSharedSessionAuthority() throws Exception {
        WebSocketSession firstSession = session("backend-1-session");
        WebSocketSession secondSession = session("backend-2-session");
        NotificationWebSocketRegistry backendOne = new NotificationWebSocketRegistry(guard);
        NotificationWebSocketRegistry backendTwo = new NotificationWebSocketRegistry(guard);
        when(guard.validate(IDENTITY)).thenReturn(Optional.empty());
        backendOne.register(IDENTITY, firstSession);
        backendTwo.register(IDENTITY, secondSession);

        assertEquals(1, backendOne.revalidateAll());
        assertEquals(1, backendTwo.revalidateAll());

        verify(firstSession).close(any(CloseStatus.class));
        verify(secondSession).close(any(CloseStatus.class));
    }

    private WebSocketSession session(String sessionId) {
        WebSocketSession value = org.mockito.Mockito.mock(WebSocketSession.class);
        when(value.getId()).thenReturn(sessionId);
        when(value.isOpen()).thenReturn(true);
        return value;
    }

    private AuthenticatedLoginSession authenticatedSession() {
        return new AuthenticatedLoginSession(
                11L,
                7L,
                "student",
                "a".repeat(64),
                "STUDENT",
                List.of("STUDENT"),
                List.of("api.notification.use"));
    }
}

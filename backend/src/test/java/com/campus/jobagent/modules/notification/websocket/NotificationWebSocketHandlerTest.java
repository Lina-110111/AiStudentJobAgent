/*
 * 【实时通信与消息队列模块】WebSocket 处理器单元测试
 * 功能：验证连接建立后的补发与消息处理逻辑。
 * 逻辑：包含：重连后只向新连接补发未确认通知、PING 回传原始时间戳的 PONG、ACK 只能确认当前登录用户自己的通知。
 */
package com.campus.jobagent.modules.notification.websocket;

import com.campus.jobagent.modules.notification.message.NotificationEvent;
import com.campus.jobagent.modules.notification.service.NotificationService;
import com.campus.jobagent.modules.notification.websocket.ticket.WebSocketTicketPurpose;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationWebSocketHandlerTest {

    private static final WebSocketConnectionIdentity STUDENT =
            new WebSocketConnectionIdentity(
                    7L,
                    11L,
                    "a".repeat(64),
                    WebSocketTicketPurpose.NOTIFICATION);

    @Mock
    private NotificationWebSocketRegistry registry;
    @Mock
    private NotificationService notificationService;
    @Mock
    private WebSocketSession session;

    private NotificationWebSocketHandler handler;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        handler = new NotificationWebSocketHandler(registry, notificationService, objectMapper);
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(NotificationWebSocketHandshakeInterceptor.CONNECTION_IDENTITY_ATTRIBUTE,
                STUDENT);
        when(session.getAttributes()).thenReturn(attributes);
        lenient().when(registry.revalidate(session)).thenReturn(true);
    }

    @Test
    void reconnectSendsPendingOfflineNotificationsToNewConnection() throws Exception {
        NotificationEvent offline = new NotificationEvent("offline-1", 7L, "TEST",
                "离线通知", "补发内容", "INTERVIEW", "9", LocalDateTime.now());
        when(notificationService.listPendingDelivery(7L, 200)).thenReturn(List.of(offline));

        handler.afterConnectionEstablished(session);

        verify(registry).register(STUDENT, session);
        ArgumentCaptor<String> payloads = ArgumentCaptor.forClass(String.class);
        verify(registry, times(2)).send(eq(session), payloads.capture());
        assertTrue(payloads.getAllValues().get(0).contains("CONNECTED"));
        assertTrue(payloads.getAllValues().get(1).contains("offline-1"));
    }

    @Test
    void pingReturnsPongWithOriginalTimestamp() throws Exception {
        handler.handleTextMessage(session, new TextMessage("{\"type\":\"PING\",\"clientTimestamp\":12345}"));

        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(registry).send(eq(session), payload.capture());
        assertTrue(payload.getValue().contains("PONG"));
        assertTrue(payload.getValue().contains("12345"));
    }

    @Test
    void clientAckIsRestrictedToAuthenticatedPrincipal() throws Exception {
        handler.handleTextMessage(session, new TextMessage("{\"type\":\"ACK\",\"eventId\":\"event-1\"}"));

        verify(registry).revalidate(session);
        verify(notificationService).acknowledge("event-1", 7L);
        verify(registry).send(eq(session), anyString());
    }

    @Test
    void revokedConnectionCannotAcknowledgeNotification() throws Exception {
        when(registry.revalidate(session)).thenReturn(false);

        handler.handleTextMessage(session,
                new TextMessage("{\"type\":\"ACK\",\"eventId\":\"event-1\"}"));

        verify(notificationService, never()).acknowledge(anyString(), any());
        verify(registry, never()).send(eq(session), anyString());
    }
}

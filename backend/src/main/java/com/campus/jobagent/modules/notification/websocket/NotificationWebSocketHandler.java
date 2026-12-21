/*
 * 【实时通信与消息队列模块】通知 WebSocket 业务处理器
 * 功能：处理 /ws/notifications 的连接建立、心跳、ACK 与断开清理。
 * 逻辑：连接建立后登记连接、回 CONNECTED 并补发该用户所有未确认通知；PING 回 PONG、ACK 标记送达；连接关闭或传输异常时从注册表注销。
 */
package com.campus.jobagent.modules.notification.websocket;

import com.campus.jobagent.common.exception.BizException;
import com.campus.jobagent.modules.notification.message.NotificationEvent;
import com.campus.jobagent.modules.notification.service.NotificationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.time.Instant;
import java.util.Locale;

@Component
public class NotificationWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(NotificationWebSocketHandler.class);

    private final NotificationWebSocketRegistry registry;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    public NotificationWebSocketHandler(NotificationWebSocketRegistry registry,
                                        NotificationService notificationService,
                                        ObjectMapper objectMapper) {
        this.registry = registry;
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        WebSocketConnectionIdentity identity = identity(session);
        registry.register(identity, session);
        if (!registry.revalidate(session)) {
            return;
        }
        ObjectNode connected = objectMapper.createObjectNode();
        connected.put("type", "CONNECTED");
        connected.put("serverTime", Instant.now().toString());
        registry.send(session, objectMapper.writeValueAsString(connected));

        // 连接恢复后仅向当前新连接补发未确认通知，其它在线标签页不会重复接收。
        for (NotificationEvent event :
                notificationService.listPendingDelivery(identity.userId(), 200)) {
            registry.send(session, notificationPayload(event));
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        WebSocketConnectionIdentity identity = identity(session);
        if (!registry.revalidate(session)) {
            return;
        }
        try {
            JsonNode request = objectMapper.readTree(message.getPayload());
            String type = request.path("type").asText("").toUpperCase(Locale.ROOT);
            switch (type) {
                case "PING" -> {
                    ObjectNode pong = objectMapper.createObjectNode();
                    pong.put("type", "PONG");
                    pong.put("clientTimestamp", request.path("clientTimestamp").asLong());
                    pong.put("serverTime", Instant.now().toString());
                    registry.send(session, objectMapper.writeValueAsString(pong));
                }
                case "ACK" -> {
                    String eventId = request.path("eventId").asText();
                    notificationService.acknowledge(eventId, identity.userId());
                    ObjectNode ack = objectMapper.createObjectNode();
                    ack.put("type", "ACK_OK");
                    ack.put("eventId", eventId);
                    registry.send(session, objectMapper.writeValueAsString(ack));
                }
                default -> sendError(session, "不支持的消息类型");
            }
        } catch (BizException ex) {
            sendError(session, ex.getMessage());
        } catch (Exception ex) {
            log.warn("Invalid WebSocket message, sessionId={}", session.getId(), ex);
            sendError(session, "消息格式无效");
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        registry.remove(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        registry.remove(session);
    }

    public String notificationPayload(NotificationEvent event) {
        ObjectNode envelope = objectMapper.createObjectNode();
        envelope.put("type", "NOTIFICATION");
        envelope.set("data", objectMapper.valueToTree(event));
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (Exception ex) {
            throw new IllegalStateException("通知消息序列化失败", ex);
        }
    }

    private void sendError(WebSocketSession session, String message) throws Exception {
        ObjectNode error = objectMapper.createObjectNode();
        error.put("type", "ERROR");
        error.put("message", message);
        registry.send(session, objectMapper.writeValueAsString(error));
    }

    private WebSocketConnectionIdentity identity(WebSocketSession session) {
        return (WebSocketConnectionIdentity) session.getAttributes()
                .get(NotificationWebSocketHandshakeInterceptor.CONNECTION_IDENTITY_ATTRIBUTE);
    }
}

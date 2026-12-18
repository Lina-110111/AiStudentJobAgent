package com.campus.jobagent.modules.notification.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class NotificationWebSocketRegistry {

    private static final Logger log = LoggerFactory.getLogger(NotificationWebSocketRegistry.class);

    private final Map<Long, Map<String, WebSocketSession>> sessions = new ConcurrentHashMap<>();

    public void register(Long userId, WebSocketSession session) {
        sessions.computeIfAbsent(userId, key -> new ConcurrentHashMap<>()).put(session.getId(), session);
    }

    public void remove(Long userId, WebSocketSession session) {
        Map<String, WebSocketSession> userSessions = sessions.get(userId);
        if (userSessions == null) {
            return;
        }
        userSessions.remove(session.getId(), session);
        if (userSessions.isEmpty()) {
            sessions.remove(userId, userSessions);
        }
    }

    /** 每个后端实例只推送自己持有的连接；其它实例由各自的 Kafka 消费组副本负责。 */
    public int sendToUser(Long userId, String payload) {
        Map<String, WebSocketSession> userSessions = sessions.get(userId);
        if (userSessions == null) {
            return 0;
        }
        int delivered = 0;
        for (WebSocketSession session : userSessions.values()) {
            if (send(session, payload)) {
                delivered++;
            } else {
                remove(userId, session);
            }
        }
        return delivered;
    }

    public boolean send(WebSocketSession session, String payload) {
        if (!session.isOpen()) {
            return false;
        }
        try {
            synchronized (session) {
                session.sendMessage(new TextMessage(payload));
            }
            return true;
        } catch (IOException | IllegalStateException ex) {
            log.debug("WebSocket push failed, sessionId={}", session.getId(), ex);
            return false;
        }
    }

    public int localConnectionCount() {
        return sessions.values().stream().mapToInt(Map::size).sum();
    }
}

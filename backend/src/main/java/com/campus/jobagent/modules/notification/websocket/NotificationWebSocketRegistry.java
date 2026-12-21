/*
 * 【实时通信与消息队列模块】本机 WebSocket 连接注册表
 * 功能：维护 userId → sessionId → session 的连接映射，负责注册、注销、按用户推送与失效连接清理。
 * 逻辑：每个后端实例只推送自己持有的连接，跨实例由各自的 Kafka 消费组副本负责，因此推送不在实例间转发。
 */
package com.campus.jobagent.modules.notification.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 当前 JVM 中的 WebSocket 连接注册表。
 *
 * <p>所有业务发送都先重新检查共享 TokenSession 和当前权限。周期任务与推送前检查使用同一
 * 校验入口，周期任务只负责关闭连接，不保存或复用“上次有效”的授权结果。</p>
 */
@Component
public class NotificationWebSocketRegistry {

    private static final Logger log = LoggerFactory.getLogger(NotificationWebSocketRegistry.class);
    private static final CloseStatus SESSION_INVALID =
            new CloseStatus(1008, "Login session is no longer valid");

    private final NotificationWebSocketSessionGuard sessionGuard;
    private final Object membershipLock = new Object();
    private final ConcurrentMap<String, ManagedConnection> bySessionId =
            new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Set<String>> byUserId = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Set<String>> byLoginSessionId =
            new ConcurrentHashMap<>();

    public NotificationWebSocketRegistry(NotificationWebSocketSessionGuard sessionGuard) {
        this.sessionGuard = sessionGuard;
    }

    public void register(WebSocketConnectionIdentity identity, WebSocketSession session) {
        ManagedConnection connection = new ManagedConnection(identity, session);
        synchronized (membershipLock) {
            ManagedConnection existing = bySessionId.putIfAbsent(session.getId(), connection);
            if (existing != null) {
                return;
            }
            byUserId.computeIfAbsent(identity.userId(), ignored ->
                    ConcurrentHashMap.newKeySet()).add(session.getId());
            byLoginSessionId.computeIfAbsent(identity.sessionId(), ignored ->
                    ConcurrentHashMap.newKeySet()).add(session.getId());
        }
    }

    /** 对单个连接立即重新检查共享登录状态；失败时关闭并移除。 */
    public boolean revalidate(WebSocketSession session) {
        ManagedConnection connection = bySessionId.get(session.getId());
        return connection != null && validateConnection(connection);
    }

    /** 周期任务使用服务端调度，不依赖客户端是否发送 PING。 */
    @Scheduled(
            fixedDelayString = "${app.notification.websocket.revalidation-delay-ms:5000}",
            initialDelayString = "${app.notification.websocket.revalidation-initial-delay-ms:5000}")
    public void scheduledRevalidation() {
        revalidateAll();
    }

    public int revalidateAll() {
        int closed = 0;
        for (ManagedConnection connection : new ArrayList<>(bySessionId.values())) {
            if (!validateConnection(connection)) {
                closed++;
            }
        }
        return closed;
    }

    /** 每个后端实例只推送自己持有的连接；其它实例由各自的 Kafka 消费组副本负责。 */
    public int sendToUser(Long userId, String payload) {
        Set<String> sessionIds = byUserId.get(userId);
        if (sessionIds == null || sessionIds.isEmpty()) {
            return 0;
        }
        int delivered = 0;
        for (String sessionId : new ArrayList<>(sessionIds)) {
            ManagedConnection connection = bySessionId.get(sessionId);
            if (connection != null && sendValidated(connection, payload)) {
                delivered++;
            }
        }
        return delivered;
    }

    public boolean send(WebSocketSession session, String payload) {
        ManagedConnection connection = bySessionId.get(session.getId());
        return connection != null && sendValidated(connection, payload);
    }

    public int closeByLoginSession(Long loginSessionId) {
        Set<String> sessionIds = byLoginSessionId.get(loginSessionId);
        if (sessionIds == null) {
            return 0;
        }
        int closed = 0;
        for (String sessionId : new ArrayList<>(sessionIds)) {
            ManagedConnection connection = bySessionId.get(sessionId);
            if (connection != null) {
                closeForInvalidSession(connection);
                closed++;
            }
        }
        return closed;
    }

    public int closeByUserId(Long userId) {
        Set<String> sessionIds = byUserId.get(userId);
        if (sessionIds == null) {
            return 0;
        }
        int closed = 0;
        for (String sessionId : new ArrayList<>(sessionIds)) {
            ManagedConnection connection = bySessionId.get(sessionId);
            if (connection != null) {
                closeForInvalidSession(connection);
                closed++;
            }
        }
        return closed;
    }

    /** 连接关闭或传输异常回调可重复调用。 */
    public void remove(WebSocketSession session) {
        ManagedConnection connection = bySessionId.get(session.getId());
        if (connection == null) {
            return;
        }
        synchronized (connection) {
            connection.state = ConnectionState.CLOSED;
        }
        unregister(connection);
    }

    public int localConnectionCount() {
        return bySessionId.size();
    }

    private boolean validateConnection(ManagedConnection connection) {
        boolean invalid = false;
        synchronized (connection) {
            if (connection.state != ConnectionState.ACTIVE) {
                return false;
            }
            if (!connection.session.isOpen()
                    || !isStillAuthorized(connection.identity)) {
                connection.state = ConnectionState.CLOSING;
                invalid = true;
            }
        }
        if (invalid) {
            closeForInvalidSession(connection);
            return false;
        }
        return true;
    }

    private boolean sendValidated(ManagedConnection connection, String payload) {
        boolean close = false;
        boolean delivered = false;
        synchronized (connection) {
            if (connection.state != ConnectionState.ACTIVE) {
                return false;
            }
            if (!connection.session.isOpen()) {
                connection.state = ConnectionState.CLOSING;
                close = true;
            } else if (!isStillAuthorized(connection.identity)) {
                connection.state = ConnectionState.CLOSING;
                close = true;
            } else {
                try {
                    connection.session.sendMessage(new TextMessage(payload));
                    delivered = true;
                } catch (IOException | IllegalStateException ex) {
                    connection.state = ConnectionState.CLOSING;
                    close = true;
                    log.debug("WebSocket push failed, sessionId={}", connection.session.getId(), ex);
                }
            }
        }
        if (close) {
            closeForInvalidSession(connection);
        }
        return delivered;
    }

    /**
     * 校验服务异常同样按失效处理，避免数据库暂时不可用时继续推送或积压未决发送。
     */
    private boolean isStillAuthorized(WebSocketConnectionIdentity identity) {
        try {
            return sessionGuard.validate(identity).isPresent();
        } catch (RuntimeException ex) {
            log.debug("WebSocket session validation unavailable, userId={}", identity.userId());
            return false;
        }
    }

    private void closeForInvalidSession(ManagedConnection connection) {
        synchronized (connection) {
            if (connection.state == ConnectionState.CLOSED) {
                return;
            }
            connection.state = ConnectionState.CLOSING;
        }
        unregister(connection);
        try {
            if (connection.session.isOpen()) {
                connection.session.close(SESSION_INVALID);
            }
        } catch (IOException | IllegalStateException ex) {
            log.debug("WebSocket close failed, sessionId={}", connection.session.getId(), ex);
        } finally {
            synchronized (connection) {
                connection.state = ConnectionState.CLOSED;
            }
        }
    }

    private void unregister(ManagedConnection connection) {
        String sessionId = connection.session.getId();
        synchronized (membershipLock) {
            bySessionId.remove(sessionId, connection);
            removeIndexEntry(byUserId, connection.identity.userId(), sessionId);
            removeIndexEntry(byLoginSessionId, connection.identity.sessionId(), sessionId);
        }
    }

    private void removeIndexEntry(ConcurrentMap<Long, Set<String>> index,
                                  Long key,
                                  String sessionId) {
        Set<String> sessionIds = index.get(key);
        if (sessionIds != null) {
            sessionIds.remove(sessionId);
            if (sessionIds.isEmpty()) {
                index.remove(key, sessionIds);
            }
        }
    }

    private enum ConnectionState {
        ACTIVE,
        CLOSING,
        CLOSED
    }

    private static final class ManagedConnection {
        private final WebSocketConnectionIdentity identity;
        private final WebSocketSession session;
        private ConnectionState state = ConnectionState.ACTIVE;

        private ManagedConnection(
                WebSocketConnectionIdentity identity,
                WebSocketSession session) {
            this.identity = identity;
            this.session = session;
        }
    }
}

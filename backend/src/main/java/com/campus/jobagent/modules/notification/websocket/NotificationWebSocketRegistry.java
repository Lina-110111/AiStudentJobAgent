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
 *
 * <p>三张索引：</p>
 * <ul>
 *   <li>bySessionId：WebSocket 连接 ID → 连接对象，主索引；</li>
 *   <li>byUserId：用户 ID → 连接集合，用于按人推送、按人踢下线；</li>
 *   <li>byLoginSessionId：登录会话 ID → 连接集合，退出登录时精确关闭对应连接。</li>
 * </ul>
 */
@Component
public class NotificationWebSocketRegistry {

    private static final Logger log = LoggerFactory.getLogger(NotificationWebSocketRegistry.class);
    /** 1008 = Policy Violation：会话失效时以此码关闭，前端可据此重新登录 */
    private static final CloseStatus SESSION_INVALID =
            new CloseStatus(1008, "Login session is no longer valid");

    private final NotificationWebSocketSessionGuard sessionGuard;
    /** 索引增删的统一锁，避免三张索引出现不一致 */
    private final Object membershipLock = new Object();
    private final ConcurrentMap<String, ManagedConnection> bySessionId =
            new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Set<String>> byUserId = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Set<String>> byLoginSessionId =
            new ConcurrentHashMap<>();

    public NotificationWebSocketRegistry(NotificationWebSocketSessionGuard sessionGuard) {
        this.sessionGuard = sessionGuard;
    }

    /**
     * 注册一条新连接，同时维护用户与登录会话两个索引。
     *
     * @param identity 握手时校验通过的连接身份
     * @param session  WebSocket 会话
     */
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

    /**
     * 对单个连接立即重新检查共享登录状态；失败时关闭并移除。
     *
     * @param session 目标连接
     * @return 连接仍然有效返回 true
     */
    public boolean revalidate(WebSocketSession session) {
        ManagedConnection connection = bySessionId.get(session.getId());
        return connection != null && validateConnection(connection);
    }

    /**
     * 周期复核：默认每 5 秒检查一次所有连接的登录会话。
     *
     * <p>使用服务端调度，不依赖客户端是否发送 PING，确保退出登录后连接能被及时关闭。</p>
     */
    @Scheduled(
            fixedDelayString = "${app.notification.websocket.revalidation-delay-ms:5000}",
            initialDelayString = "${app.notification.websocket.revalidation-initial-delay-ms:5000}")
    public void scheduledRevalidation() {
        revalidateAll();
    }

    /**
     * 复核全部本机连接。
     *
     * @return 本轮被关闭的连接数量
     */
    public int revalidateAll() {
        int closed = 0;
        for (ManagedConnection connection : new ArrayList<>(bySessionId.values())) {
            if (!validateConnection(connection)) {
                closed++;
            }
        }
        return closed;
    }

    /**
     * 按用户推送消息，只推本实例持有的连接；其它实例由各自的 Kafka 消费副本负责。
     *
     * @param userId  目标用户
     * @param payload 消息内容（JSON）
     * @return 实际推送成功的连接数
     */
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

    /**
     * 向指定连接推送，推送前同样复核登录状态。
     *
     * @param session 目标连接
     * @param payload 消息内容
     * @return 推送成功返回 true
     */
    public boolean send(WebSocketSession session, String payload) {
        ManagedConnection connection = bySessionId.get(session.getId());
        return connection != null && sendValidated(connection, payload);
    }

    /**
     * 关闭某个登录会话对应的所有连接，用于退出登录、修改密码后的即时生效。
     *
     * @param loginSessionId TokenSession ID
     * @return 被关闭的连接数
     */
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

    /**
     * 关闭某个用户的全部连接，用于账号被禁用等场景。
     *
     * @param userId 用户 ID
     * @return 被关闭的连接数
     */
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

    /**
     * 移除连接（连接关闭或传输异常时回调），可重复调用，幂等。
     *
     * @param session 待移除连接
     */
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

    /** @return 当前实例持有的连接数，用于运维状态展示 */
    public int localConnectionCount() {
        return bySessionId.size();
    }

    /**
     * 校验单条连接：连接已关闭或登录状态失效时转为 CLOSING 并关闭。
     *
     * @return 连接仍有效返回 true
     */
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

    /**
     * 推送前的统一检查：状态、连接是否打开、登录会话是否仍有效，全部通过才发送。
     *
     * <p>发送与状态变更在同一个连接锁内完成，避免与定时复核并发时出现半关闭状态。</p>
     *
     * @return 推送成功返回 true；连接失效或发送异常时关闭连接并返回 false
     */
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
     *
     * @param identity 连接身份
     * @return 会话有效返回 true；校验失败或异常返回 false
     */
    private boolean isStillAuthorized(WebSocketConnectionIdentity identity) {
        try {
            return sessionGuard.validate(identity).isPresent();
        } catch (RuntimeException ex) {
            log.debug("WebSocket session validation unavailable, userId={}", identity.userId());
            return false;
        }
    }

    /**
     * 关闭失效连接：先从索引移除，再以 1008 关闭，保证后续推送不会再选中它。
     *
     * @param connection 目标连接
     */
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

    /** 从三张索引中同时移除连接，保持索引一致 */
    private void unregister(ManagedConnection connection) {
        String sessionId = connection.session.getId();
        synchronized (membershipLock) {
            bySessionId.remove(sessionId, connection);
            removeIndexEntry(byUserId, connection.identity.userId(), sessionId);
            removeIndexEntry(byLoginSessionId, connection.identity.sessionId(), sessionId);
        }
    }

    /** 删除索引项；集合为空时连同 key 一起清理，防止空集合越积越多 */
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

    /** 连接生命周期：正常 → 关闭中 → 已关闭 */
    private enum ConnectionState {
        ACTIVE,
        CLOSING,
        CLOSED
    }

    /** 注册表内部保存的连接对象：身份 + 会话 + 当前状态 */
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

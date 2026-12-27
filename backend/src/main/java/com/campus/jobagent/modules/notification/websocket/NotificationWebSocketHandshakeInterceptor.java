/*
 * 【实时通信与消息队列模块】WebSocket 握手拦截器
 * 功能：在握手阶段校验短期票据并把用户身份放进会话属性。
 * 逻辑：从 URL 的 ticket 参数解析 JWT 票据，解析失败直接返回 401 拒绝握手，后续 handler 通过会话属性拿到当前用户。
 */
package com.campus.jobagent.modules.notification.websocket;

import com.campus.jobagent.modules.notification.websocket.ticket.WebSocketTicketRecord;
import com.campus.jobagent.modules.notification.websocket.ticket.WebSocketTicketService;
import com.campus.jobagent.modules.notification.websocket.ticket.WebSocketTicketUnavailableException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

/**
 * WebSocket 握手拦截器：连接建立前的唯一身份校验点。
 *
 * <p>因为 SecurityConfig 中 /ws/notifications 是放行的，真正的认证在这里完成：
 * 票据无效返回 401，Redis 等基础设施不可用返回 503（fail-closed，不放行未验证连接）。</p>
 */
@Component
public class NotificationWebSocketHandshakeInterceptor implements HandshakeInterceptor {

    /** 写入 WebSocket 会话属性的键，后续推送、ACK、定时复核都从这里取连接身份 */
    public static final String CONNECTION_IDENTITY_ATTRIBUTE = "notificationConnectionIdentity";

    private final WebSocketTicketService ticketService;
    private final NotificationWebSocketSessionGuard sessionGuard;

    public NotificationWebSocketHandshakeInterceptor(
            WebSocketTicketService ticketService,
            NotificationWebSocketSessionGuard sessionGuard) {
        this.ticketService = ticketService;
        this.sessionGuard = sessionGuard;
    }

    /**
     * 握手前校验：消费一次性 Ticket → 复核登录会话 → 把连接身份写入会话属性。
     *
     * <p>顺序不能反：Ticket 被消费后再校验会话，即使会话失效 Ticket 也不会被退回，
     * 避免同一张票被反复尝试。</p>
     *
     * @param request    握手请求，票据从 URL 的 ticket 参数读取
     * @param response   握手响应，用于写入 401 或 503
     * @param attributes WebSocket 会话属性，身份对象在此传递
     * @return true 允许升级连接；false 拒绝握手
     */
    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        String ticket = UriComponentsBuilder.fromUri(request.getURI()).build()
                .getQueryParams().getFirst("ticket");
        try {
            WebSocketTicketRecord record = ticketService.consume(ticket);
            WebSocketConnectionIdentity identity = record.toConnectionIdentity();
            if (sessionGuard.validate(identity).isEmpty()) {
                throw new IllegalArgumentException("登录会话已失效");
            }
            attributes.put(CONNECTION_IDENTITY_ATTRIBUTE, identity);
            return true;
        } catch (WebSocketTicketUnavailableException | DataAccessException ex) {
            response.setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
            return false;
        } catch (RuntimeException ex) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
    }

    /** 握手后无需额外处理，身份已在 beforeHandshake 中写入会话属性 */
    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // no-op
    }
}

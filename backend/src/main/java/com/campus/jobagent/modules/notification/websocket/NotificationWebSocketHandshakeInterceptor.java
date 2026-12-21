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

@Component
public class NotificationWebSocketHandshakeInterceptor implements HandshakeInterceptor {

    public static final String CONNECTION_IDENTITY_ATTRIBUTE = "notificationConnectionIdentity";

    private final WebSocketTicketService ticketService;
    private final NotificationWebSocketSessionGuard sessionGuard;

    public NotificationWebSocketHandshakeInterceptor(
            WebSocketTicketService ticketService,
            NotificationWebSocketSessionGuard sessionGuard) {
        this.ticketService = ticketService;
        this.sessionGuard = sessionGuard;
    }

    /** 握手校验：解析 URL 上的 ticket 票据并把用户身份写入 session 属性，票据无效直接返回 401 拒绝握手。 */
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

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // no-op
    }
}

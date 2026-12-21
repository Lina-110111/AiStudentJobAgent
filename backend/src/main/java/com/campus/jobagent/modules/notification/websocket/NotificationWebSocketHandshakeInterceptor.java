/*
 * 【实时通信与消息队列模块】WebSocket 握手拦截器
 * 功能：在握手阶段校验短期票据并把用户身份放进会话属性。
 * 逻辑：从 URL 的 ticket 参数解析 JWT 票据，解析失败直接返回 401 拒绝握手，后续 handler 通过会话属性拿到当前用户。
 */
package com.campus.jobagent.modules.notification.websocket;

import com.campus.jobagent.security.JwtPrincipal;
import com.campus.jobagent.security.JwtTokenProvider;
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

    public static final String PRINCIPAL_ATTRIBUTE = "notificationPrincipal";

    private final JwtTokenProvider tokenProvider;

    public NotificationWebSocketHandshakeInterceptor(JwtTokenProvider tokenProvider) {
        this.tokenProvider = tokenProvider;
    }

    /** 握手校验：解析 URL 上的 ticket 票据并把用户身份写入 session 属性，票据无效直接返回 401 拒绝握手。 */
    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        String ticket = UriComponentsBuilder.fromUri(request.getURI()).build()
                .getQueryParams().getFirst("ticket");
        try {
            JwtPrincipal principal = tokenProvider.parseWebSocketTicket(ticket);
            if (principal.userId() == null) {
                throw new IllegalArgumentException("票据缺少用户ID");
            }
            attributes.put(PRINCIPAL_ATTRIBUTE, principal);
            return true;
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

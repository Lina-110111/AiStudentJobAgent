package com.campus.jobagent.modules.notification.websocket.ticket;

import com.campus.jobagent.security.AuthenticatedLoginSession;

import java.util.Locale;
import java.util.Optional;

/**
 * WebSocket 票据的服务端固定用途及当前权限要求。
 *
 * <p>用途由签发接口固定传入，客户端不能选择，也不在票据中携带角色或权限。</p>
 */
public enum WebSocketTicketPurpose {

    NOTIFICATION("api.notification.use"),
    DASHBOARD("api.dashboard.wsTicket");

    private final String requiredPermission;

    WebSocketTicketPurpose(String requiredPermission) {
        this.requiredPermission = requiredPermission;
    }

    public String requiredPermission() {
        return requiredPermission;
    }

    public boolean isPermitted(AuthenticatedLoginSession session) {
        return session != null && session.hasPermission(requiredPermission);
    }

    public static Optional<WebSocketTicketPurpose> fromValue(String value) {
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(valueOf(value.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}

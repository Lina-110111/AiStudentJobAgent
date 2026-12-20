package com.campus.jobagent.modules.notification.websocket;

import com.campus.jobagent.security.AuthenticatedLoginSession;
import com.campus.jobagent.security.LoginSessionValidator;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.Optional;

/** 对已建立的 WebSocket 连接执行与 REST 相同的当前会话和权限校验。 */
@Component
public class NotificationWebSocketSessionGuard {

    private final LoginSessionValidator loginSessionValidator;

    public NotificationWebSocketSessionGuard(LoginSessionValidator loginSessionValidator) {
        this.loginSessionValidator = loginSessionValidator;
    }

    public Optional<AuthenticatedLoginSession> validate(WebSocketConnectionIdentity identity) {
        if (identity == null || identity.userId() == null || identity.sessionId() == null) {
            return Optional.empty();
        }
        return loginSessionValidator.validate(identity.userId(), identity.jtiHash())
                .filter(session -> Objects.equals(session.sessionId(), identity.sessionId()))
                .filter(identity.purpose()::isPermitted);
    }
}

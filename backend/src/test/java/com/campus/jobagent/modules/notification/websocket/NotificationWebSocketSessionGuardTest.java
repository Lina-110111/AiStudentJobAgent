package com.campus.jobagent.modules.notification.websocket;

import com.campus.jobagent.modules.notification.websocket.ticket.WebSocketTicketPurpose;
import com.campus.jobagent.security.AuthenticatedLoginSession;
import com.campus.jobagent.security.LoginSessionValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationWebSocketSessionGuardTest {

    private static final String JTI_HASH = "a".repeat(64);
    private static final WebSocketConnectionIdentity IDENTITY =
            new WebSocketConnectionIdentity(
                    7L,
                    11L,
                    JTI_HASH,
                    WebSocketTicketPurpose.NOTIFICATION);

    @Mock
    private LoginSessionValidator validator;

    private NotificationWebSocketSessionGuard guard;

    @BeforeEach
    void setUp() {
        guard = new NotificationWebSocketSessionGuard(validator);
    }

    @Test
    void activeBoundSessionWithCurrentPermissionIsAccepted() {
        when(validator.validate(7L, JTI_HASH))
                .thenReturn(Optional.of(session(List.of("api.notification.use"))));

        assertTrue(guard.validate(IDENTITY).isPresent());
    }

    @Test
    void revokedSessionIsRejected() {
        when(validator.validate(7L, JTI_HASH)).thenReturn(Optional.empty());

        assertTrue(guard.validate(IDENTITY).isEmpty());
    }

    @Test
    void changedTokenSessionIsRejected() {
        when(validator.validate(7L, JTI_HASH))
                .thenReturn(Optional.of(new AuthenticatedLoginSession(
                        99L,
                        7L,
                        "student",
                        JTI_HASH,
                        "STUDENT",
                        List.of("STUDENT"),
                        List.of("api.notification.use"))));

        assertTrue(guard.validate(IDENTITY).isEmpty());
    }

    @Test
    void revokedPermissionIsRejected() {
        when(validator.validate(7L, JTI_HASH))
                .thenReturn(Optional.of(session(List.of("data.self"))));

        assertTrue(guard.validate(IDENTITY).isEmpty());
    }

    private AuthenticatedLoginSession session(List<String> permissions) {
        return new AuthenticatedLoginSession(
                11L,
                7L,
                "student",
                JTI_HASH,
                "STUDENT",
                List.of("STUDENT"),
                permissions);
    }
}

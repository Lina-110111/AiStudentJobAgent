package com.campus.jobagent.security;

import com.campus.jobagent.modules.auth.service.TokenSessionService;
import com.campus.jobagent.modules.auth.vo.TokenSessionView;
import com.campus.jobagent.modules.user.service.RolePermissionQueryService;
import com.campus.jobagent.modules.user.service.UserQueryService;
import com.campus.jobagent.modules.user.vo.UserAccountView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginSessionValidatorTest {

    private static final String JTI_HASH = "a".repeat(64);

    @Mock
    private TokenSessionService tokenSessionService;
    @Mock
    private UserQueryService userQueryService;
    @Mock
    private RolePermissionQueryService rolePermissionQueryService;

    private LoginSessionValidator validator;

    @BeforeEach
    void setUp() {
        validator = new LoginSessionValidator(
                tokenSessionService,
                userQueryService,
                rolePermissionQueryService);
    }

    @Test
    void activeSessionCarriesCurrentDatabaseAuthorities() {
        activeSession();
        activeUser();
        when(rolePermissionQueryService.findRoleCodesByUserId(7L))
                .thenReturn(List.of("STUDENT"));
        when(rolePermissionQueryService.findPermissionCodesByUserId(7L))
                .thenReturn(List.of("api.notification.use"));

        AuthenticatedLoginSession result =
                validator.validate(7L, JTI_HASH).orElseThrow();

        assertEquals(11L, result.sessionId());
        assertEquals(7L, result.userId());
        assertTrue(result.hasPermission("api.notification.use"));
        assertTrue(result.authorityValues().contains("ROLE_STUDENT"));
    }

    @Test
    void revokedOrExpiredTokenSessionIsRejected() {
        when(tokenSessionService.findActiveByJtiHash(JTI_HASH))
                .thenReturn(Optional.empty());

        assertTrue(validator.validate(7L, JTI_HASH).isEmpty());
    }

    @Test
    void sessionOwnedByAnotherUserIsRejected() {
        when(tokenSessionService.findActiveByJtiHash(JTI_HASH))
                .thenReturn(Optional.of(session(7L)));

        assertTrue(validator.validate(8L, JTI_HASH).isEmpty());
    }

    @Test
    void disabledOrDeletedUserIsRejected() {
        activeSession();
        when(userQueryService.findById(7L))
                .thenReturn(Optional.of(user(0)))
                .thenReturn(Optional.empty());

        assertTrue(validator.validate(7L, JTI_HASH).isEmpty());
        assertTrue(validator.validate(7L, JTI_HASH).isEmpty());
    }

    @Test
    void userWithoutCurrentRolesIsRejected() {
        activeSession();
        activeUser();
        when(rolePermissionQueryService.findRoleCodesByUserId(7L))
                .thenReturn(List.of());

        assertTrue(validator.validate(7L, JTI_HASH).isEmpty());
    }

    private void activeSession() {
        when(tokenSessionService.findActiveByJtiHash(JTI_HASH))
                .thenReturn(Optional.of(session(7L)));
    }

    private TokenSessionView session(Long userId) {
        return new TokenSessionView(
                11L,
                userId,
                LocalDateTime.now().minusMinutes(1),
                LocalDateTime.now().plusMinutes(30),
                null);
    }

    private void activeUser() {
        when(userQueryService.findById(7L)).thenReturn(Optional.of(user(1)));
    }

    private UserAccountView user(int status) {
        return new UserAccountView(
                7L,
                "student",
                "张同学",
                null,
                "student@example.com",
                LocalDateTime.now(),
                status,
                false);
    }
}

package com.campus.jobagent.security;

import com.campus.jobagent.modules.auth.config.AuthSecurityProperties;
import com.campus.jobagent.modules.auth.security.HmacSha256Service;
import com.campus.jobagent.modules.auth.service.TokenSessionService;
import com.campus.jobagent.modules.auth.vo.TokenSessionView;
import com.campus.jobagent.modules.user.service.RolePermissionQueryService;
import com.campus.jobagent.modules.user.service.UserQueryService;
import com.campus.jobagent.modules.user.vo.UserAccountView;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    private static final String SECRET =
            "test-jwt-secret-with-at-least-32-bytes-123456789";
    private static final String ISSUER = "test-issuer";
    private static final String JTI = "session-jti-001";

    @Mock
    private TokenSessionService tokenSessionService;

    @Mock
    private UserQueryService userQueryService;

    @Mock
    private RolePermissionQueryService rolePermissionQueryService;

    private JwtTokenProvider jwtTokenProvider;
    private HmacSha256Service hmacService;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        jwtTokenProvider = new JwtTokenProvider(SECRET, 60, ISSUER);
        hmacService = new HmacSha256Service(properties());
        LoginSessionValidator sessionValidator = new LoginSessionValidator(
                tokenSessionService,
                userQueryService,
                rolePermissionQueryService);
        filter = new JwtAuthenticationFilter(
                jwtTokenProvider,
                hmacService,
                sessionValidator);
        lenient().when(tokenSessionService.findActiveByJtiHash(anyString()))
                .thenReturn(Optional.of(new TokenSessionView(
                        1L,
                        1L,
                        LocalDateTime.now().minusMinutes(1),
                        LocalDateTime.now().plusMinutes(30),
                        null)));
        lenient().when(userQueryService.findById(1L))
                .thenReturn(Optional.of(activeUser()));
        lenient().when(rolePermissionQueryService.findRoleCodesByUserId(1L))
                .thenReturn(List.of("STUDENT"));
        lenient().when(rolePermissionQueryService.findPermissionCodesByUserId(1L))
                .thenReturn(List.of("page.home", "data.self"));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void validJwtWithActiveDatabaseSessionAuthenticates() throws Exception {
        String token = jwtTokenProvider.generateTokenWithJti(
                1L, "student01", List.of("STUDENT"), JTI);

        perform(token);

        var authentication = SecurityContextHolder.getContext().getAuthentication();
        JwtPrincipal principal = (JwtPrincipal) authentication.getPrincipal();
        assertEquals(1L, principal.userId());
        assertEquals(JTI, principal.jti());
        assertEquals(List.of("STUDENT"), principal.roleCodes());
        AuthenticatedLoginSession loginSession =
                assertInstanceOf(AuthenticatedLoginSession.class,
                        authentication.getDetails());
        assertEquals(1L, loginSession.sessionId());
        assertEquals(hmacService.hash(JTI), loginSession.jtiHash());
        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_STUDENT")));
        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("page.home")));
        verify(tokenSessionService).findActiveByJtiHash(hmacService.hash(JTI));
    }

    @Test
    void expiredJwtIsRejectedBeforeDatabaseQueries() throws Exception {
        String token = signedToken(
                JTI,
                List.of("STUDENT"),
                List.of(),
                Instant.now().minusSeconds(1));

        perform(token);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(tokenSessionService);
    }

    @Test
    void missingDatabaseSessionIsRejected() throws Exception {
        when(tokenSessionService.findActiveByJtiHash(anyString()))
                .thenReturn(Optional.empty());

        perform(jwtTokenProvider.generateTokenWithJti(
                1L, "student01", List.of("STUDENT"), JTI));

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void revokedDatabaseSessionIsRejected() throws Exception {
        when(tokenSessionService.findActiveByJtiHash(anyString()))
                .thenReturn(Optional.empty());

        perform(jwtTokenProvider.generateTokenWithJti(
                1L, "student01", List.of("STUDENT"), JTI));

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void logoutMakesPreviouslyValidJwtRejectedOnNextRequest() throws Exception {
        TokenSessionView activeSession = new TokenSessionView(
                1L,
                1L,
                LocalDateTime.now().minusMinutes(1),
                LocalDateTime.now().plusMinutes(30),
                null);
        when(tokenSessionService.findActiveByJtiHash(anyString()))
                .thenReturn(Optional.of(activeSession))
                .thenReturn(Optional.empty());
        String token = jwtTokenProvider.generateTokenWithJti(
                1L, "student01", List.of("STUDENT"), JTI);

        perform(token);
        assertTrue(SecurityContextHolder.getContext().getAuthentication().isAuthenticated());

        SecurityContextHolder.clearContext();
        perform(token);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void passwordChangeRevokesAllSessionsAndRejectsPreviousJwt() throws Exception {
        TokenSessionView activeSession = new TokenSessionView(
                1L,
                1L,
                LocalDateTime.now().minusMinutes(1),
                LocalDateTime.now().plusMinutes(30),
                null);
        when(tokenSessionService.findActiveByJtiHash(anyString()))
                .thenReturn(Optional.of(activeSession))
                .thenReturn(Optional.empty());
        String token = jwtTokenProvider.generateTokenWithJti(
                1L, "student01", List.of("STUDENT"), JTI);

        perform(token);
        assertTrue(SecurityContextHolder.getContext().getAuthentication().isAuthenticated());

        SecurityContextHolder.clearContext();
        perform(token);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void expiredDatabaseSessionIsRejected() throws Exception {
        when(tokenSessionService.findActiveByJtiHash(anyString()))
                .thenReturn(Optional.empty());

        perform(jwtTokenProvider.generateTokenWithJti(
                1L, "student01", List.of("STUDENT"), JTI));

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void disabledUserIsRejected() throws Exception {
        when(userQueryService.findById(1L))
                .thenReturn(Optional.of(new UserAccountView(
                        1L,
                        "student01",
                        "张同学",
                        null,
                        "student@example.com",
                        LocalDateTime.now(),
                        0,
                        false)));

        perform(jwtTokenProvider.generateTokenWithJti(
                1L, "student01", List.of("STUDENT"), JTI));

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void deletedUserIsRejected() throws Exception {
        when(userQueryService.findById(1L)).thenReturn(Optional.empty());

        perform(jwtTokenProvider.generateTokenWithJti(
                1L, "student01", List.of("STUDENT"), JTI));

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void databasePermissionChangeIsAppliedOnNextRequest() throws Exception {
        when(rolePermissionQueryService.findPermissionCodesByUserId(1L))
                .thenReturn(List.of("data.self"))
                .thenReturn(List.of("api.user.create"));
        String token = jwtTokenProvider.generateTokenWithJti(
                1L, "student01", List.of("STUDENT"), JTI);

        perform(token);
        var firstAuthorities =
                SecurityContextHolder.getContext().getAuthentication().getAuthorities();
        assertTrue(firstAuthorities.stream()
                .noneMatch(authority -> authority.getAuthority().equals("api.user.create")));

        SecurityContextHolder.clearContext();
        perform(token);
        var latestAuthorities =
                SecurityContextHolder.getContext().getAuthentication().getAuthorities();
        assertTrue(latestAuthorities.stream()
                .anyMatch(authority -> authority.getAuthority().equals("api.user.create")));
    }

    @Test
    void forgedJwtPermissionsCannotElevateDatabasePermissions() throws Exception {
        String token = signedToken(
                JTI,
                List.of("COLLEGE_ADMIN"),
                List.of("api.user.create", "button.role.permission"),
                Instant.now().plusSeconds(3600));

        perform(token);

        var authorities =
                SecurityContextHolder.getContext().getAuthentication().getAuthorities();
        assertTrue(authorities.stream()
                .noneMatch(authority ->
                        authority.getAuthority().equals("ROLE_COLLEGE_ADMIN")));
        assertTrue(authorities.stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_STUDENT")));
        assertTrue(authorities.stream()
                .noneMatch(authority -> authority.getAuthority().equals("api.user.create")));
        assertTrue(authorities.stream()
                .anyMatch(authority -> authority.getAuthority().equals("data.self")));
    }

    @Test
    void invalidJwtClearsPreviousAuthentication() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "old-user", null, List.of()));

        perform("invalid-token");

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    private void perform(String token) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/test");
        request.addHeader("Authorization", "Bearer " + token);
        filter.doFilter(
                request,
                new MockHttpServletResponse(),
                new MockFilterChain());
    }

    private String signedToken(
            String jti,
            List<String> roles,
            List<String> permissions,
            Instant expiration) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(ISSUER)
                .subject("student01")
                .id(jti)
                .claim("userId", 1L)
                .claim("roleCode", roles.get(0))
                .claim("roles", roles)
                .claim("permissions", permissions)
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(expiration))
                .signWith(
                        Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)),
                        Jwts.SIG.HS256)
                .compact();
    }

    private UserAccountView activeUser() {
        return new UserAccountView(
                1L,
                "student01",
                "张同学",
                null,
                "student@example.com",
                LocalDateTime.now(),
                1,
                false);
    }

    private AuthSecurityProperties properties() {
        AuthSecurityProperties properties = new AuthSecurityProperties();
        properties.setHmacSecret(
                "test-hmac-secret-with-at-least-32-bytes-123456");
        return properties;
    }
}

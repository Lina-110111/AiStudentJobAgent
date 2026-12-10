package com.campus.jobagent.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtTokenProviderTest {

    private static final String SECRET =
            "test-only-secret-key-with-at-least-32-bytes-123456";

    @Test
    void generatesAndParsesToken() {
        JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60, "test-issuer");
        String token = provider.generateToken(
                1L, "student01", "STUDENT", List.of("profile:view"));

        assertTrue(provider.validate(token));
        Claims claims = provider.parseClaims(token);
        JwtPrincipal principal = provider.toPrincipal(claims);

        assertEquals(1L, principal.userId());
        assertEquals("student01", principal.username());
        assertEquals("STUDENT", principal.roleCode());
        assertEquals(List.of("STUDENT"), principal.roleCodes());
        assertEquals(List.of("profile:view"), provider.getPermissions(claims));
    }

    @Test
    void generatesJtiAndMultipleRolesWithoutLongLivedPermissions() {
        JwtTokenProvider provider = new JwtTokenProvider(SECRET, 60, "test-issuer");
        String jti = "session-jti-001";
        String token = provider.generateTokenWithJti(
                2L,
                "counselor01",
                List.of("COUNSELOR", "STUDENT"),
                jti);

        Claims claims = provider.parseClaims(token);
        JwtPrincipal principal = provider.toPrincipal(claims);

        assertEquals(jti, claims.getId());
        assertEquals(jti, principal.jti());
        assertEquals(List.of("COUNSELOR", "STUDENT"), principal.roleCodes());
        assertEquals("COUNSELOR", principal.roleCode());
        assertTrue(provider.getPermissions(claims).isEmpty());
    }

    @Test
    void blankSecretDisablesTokenValidation() {
        JwtTokenProvider provider = new JwtTokenProvider("", 60, "test-issuer");

        assertFalse(provider.isConfigured());
        assertFalse(provider.validate("invalid-token"));
    }
}

package com.campus.jobagent.security;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtTokenProviderWebSocketTicketTest {

    private final JwtTokenProvider provider = new JwtTokenProvider(
            "01234567890123456789012345678901", 720, "test-issuer");
    private final JwtPrincipal principal =
            new JwtPrincipal(7L, "student", "STUDENT", List.of("STUDENT"), "access-jti");

    @Test
    void webSocketTicketRestoresPrincipalAndUsesUniqueJti() {
        String first = provider.generateWebSocketTicket(principal);
        String second = provider.generateWebSocketTicket(principal);

        JwtPrincipal parsed = provider.parseWebSocketTicket(first);
        assertEquals(7L, parsed.userId());
        assertEquals("student", parsed.username());
        assertNotEquals(first, second);
        assertNotEquals("access-jti", parsed.jti());
    }

    @Test
    void longLivedAccessTokenCannotBeUsedForWebSocketHandshake() {
        String accessToken = provider.generateTokenWithJti(7L, "student", List.of("STUDENT"), "access-jti");
        assertTrue(provider.validate(accessToken));
        assertThrows(JwtException.class, () -> provider.parseWebSocketTicket(accessToken));
    }

    @Test
    void webSocketTicketCannotBeUsedAsApiAccessToken() {
        String ticket = provider.generateWebSocketTicket(principal);
        assertFalse(provider.validate(ticket));
    }
}

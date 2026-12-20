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

    @Test
    void webSocketTicketRestoresOnlyTicketClaimsAndUsesUniqueJti() {
        JwtTokenProvider.IssuedWebSocketTicket first =
                provider.generateWebSocketTicket("ticket-id-001", "NOTIFICATION");
        JwtTokenProvider.IssuedWebSocketTicket second =
                provider.generateWebSocketTicket("ticket-id-002", "DASHBOARD");

        JwtTokenProvider.WebSocketTicketClaims parsed =
                provider.parseWebSocketTicket(first.token());
        assertEquals("ticket-id-001", parsed.ticketId());
        assertEquals("NOTIFICATION", parsed.purpose());
        assertEquals(first.expiresAt().getEpochSecond(),
                parsed.expiresAt().getEpochSecond());
        assertNotEquals(first.ticketId(), second.ticketId());
        assertTrue(provider.parseClaims(first.token()).get("userId") == null);
        assertTrue(provider.parseClaims(first.token()).get("permissions") == null);
    }

    @Test
    void longLivedAccessTokenCannotBeUsedForWebSocketHandshake() {
        String accessToken = provider.generateTokenWithJti(7L, "student", List.of("STUDENT"), "access-jti");
        assertTrue(provider.validate(accessToken));
        assertThrows(JwtException.class, () -> provider.parseWebSocketTicket(accessToken));
    }

    @Test
    void webSocketTicketCannotBeUsedAsApiAccessToken() {
        String ticket = provider.generateWebSocketTicket(
                "ticket-id-001",
                "NOTIFICATION").token();
        assertFalse(provider.validate(ticket));
    }
}

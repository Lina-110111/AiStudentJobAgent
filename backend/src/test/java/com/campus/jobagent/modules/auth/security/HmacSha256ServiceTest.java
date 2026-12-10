package com.campus.jobagent.modules.auth.security;

import com.campus.jobagent.modules.auth.config.AuthSecurityProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HmacSha256ServiceTest {

    private HmacSha256Service hmacService;

    @BeforeEach
    void setUp() {
        hmacService = new HmacSha256Service(properties(
                "test-hmac-secret-with-at-least-32-bytes-123456"));
    }

    @Test
    void sameInputAndSecretProduceSameDigest() {
        String first = hmacService.hash("student@example.com");
        String second = hmacService.hash("student@example.com");

        assertEquals(first, second);
        assertEquals(64, first.length());
    }

    @Test
    void comparesDigestAndRejectsDifferentInput() {
        String digest = hmacService.hash("123456");

        assertTrue(hmacService.matches("123456", digest));
        assertFalse(hmacService.matches("654321", digest));
        assertFalse(hmacService.matches("123456", "not-a-valid-digest"));
    }

    @Test
    void rejectsMissingOrShortSecret() {
        assertThrows(IllegalStateException.class,
                () -> new HmacSha256Service(properties("")));
        assertThrows(IllegalStateException.class,
                () -> new HmacSha256Service(properties("too-short")));
    }

    private AuthSecurityProperties properties(String secret) {
        AuthSecurityProperties properties = new AuthSecurityProperties();
        properties.setHmacSecret(secret);
        return properties;
    }
}

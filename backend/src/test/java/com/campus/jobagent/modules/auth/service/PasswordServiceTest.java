package com.campus.jobagent.modules.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordServiceTest {

    private PasswordService passwordService;

    @BeforeEach
    void setUp() {
        passwordService = new PasswordService(new BCryptPasswordEncoder(12));
    }

    @Test
    void samePasswordProducesDifferentHashesWithRandomSalt() {
        String firstHash = passwordService.encode("StrongPass#2026");
        String secondHash = passwordService.encode("StrongPass#2026");

        assertNotEquals(firstHash, secondHash);
        assertTrue(firstHash.matches("^\\$2[aby]\\$12\\$.+"));
        assertTrue(secondHash.matches("^\\$2[aby]\\$12\\$.+"));
    }

    @Test
    void verifiesOriginalPassword() {
        String hash = passwordService.encode("StrongPass#2026");

        assertTrue(passwordService.matches("StrongPass#2026", hash));
        assertFalse(passwordService.matches("WrongPass#2026", hash));
    }

    @Test
    void rejectsPasswordsBeyondBcryptByteLimit() {
        String tooLong = "密".repeat(25);

        assertFalse(passwordService.matches(tooLong, "$2a$12$invalid"));
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> passwordService.encode(tooLong));
    }
}

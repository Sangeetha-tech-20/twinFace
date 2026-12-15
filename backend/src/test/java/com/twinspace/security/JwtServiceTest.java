package com.twinspace.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {
    @Test
    void rejectsSecretShorterThanThirtyTwoBytes() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("too-short", 3600));
    }

    @Test
    void rejectsNonPositiveTokenExpiration() {
        assertThrows(IllegalArgumentException.class,
            () -> new JwtService("test-secret-key-with-at-least-32-characters", 0));
    }
}

package com.virtualca.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderTest {

    private JwtTokenProvider tokenProvider;
    private final String secret = "a_super_secret_test_key_with_sufficient_entropy_for_hs256";

    @BeforeEach
    void setUp() {
        tokenProvider = new JwtTokenProvider(secret, 60000); // 1 minute
    }

    @Test
    void generateAndValidateToken_validToken_success() {
        UUID userId = UUID.randomUUID();
        String email = "test@virtualca.com";

        String token = tokenProvider.generateToken(userId, email);
        assertNotNull(token);
        assertTrue(tokenProvider.validateToken(token));
        assertEquals(userId, tokenProvider.getUserIdFromToken(token));
        assertEquals(email, tokenProvider.getEmailFromToken(token));
    }

    @Test
    void validateToken_invalidSignature_returnsFalse() {
        UUID userId = UUID.randomUUID();
        String token = tokenProvider.generateToken(userId, "test@virtualca.com");

        JwtTokenProvider otherProvider = new JwtTokenProvider("different_secret_key_that_is_long_enough_for_hs256_32bytes", 60000);
        assertFalse(otherProvider.validateToken(token));
    }

    @Test
    void validateToken_expiredToken_returnsFalse() {
        UUID userId = UUID.randomUUID();
        String expiredToken = tokenProvider.generateExpiredTokenForTesting(userId, "expired@virtualca.com");

        assertFalse(tokenProvider.validateToken(expiredToken));
    }

    @Test
    void validateToken_malformedToken_returnsFalse() {
        assertFalse(tokenProvider.validateToken("not.a.valid.jwt.token"));
        assertFalse(tokenProvider.validateToken(""));
        assertFalse(tokenProvider.validateToken(null));
    }

    @Test
    void prodProfile_requiresStrongJwtSecret() {
        assertThrows(IllegalStateException.class, () -> new JwtTokenProvider("", 60000, "prod"));
        assertThrows(IllegalStateException.class, () -> new JwtTokenProvider("too_short", 60000, "prod"));
        assertDoesNotThrow(() -> new JwtTokenProvider(secret, 60000, "prod"));
    }
}

package com.sos.backend.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class TokenDigestsTest {
    @Test
    void hashesOpaqueTokenDeterministicallyWithoutReturningIt() {
        String rawToken = "opaque-refresh-token";
        String digest = TokenDigests.sha256(rawToken);
        assertEquals(64, digest.length());
        assertEquals(digest, TokenDigests.sha256(rawToken));
        assertNotEquals(rawToken, digest);
    }
}

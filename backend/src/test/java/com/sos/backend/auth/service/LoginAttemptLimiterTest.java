package com.sos.backend.auth.service;

import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sos.backend.exception.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginAttemptLimiterTest {
    @Test
    void throttlesTheNinthFailedAttemptInTheSameWindow() {
        var limiter = new LoginAttemptLimiter(Clock.fixed(Instant.parse("2026-12-17T00:00:00Z"), ZoneOffset.UTC));
        for (int attempt = 0; attempt < 8; attempt++) {
            limiter.check("same-account-and-address");
            limiter.failed("same-account-and-address");
        }
        assertThrows(ApiException.class, () -> limiter.check("same-account-and-address"));
    }
}

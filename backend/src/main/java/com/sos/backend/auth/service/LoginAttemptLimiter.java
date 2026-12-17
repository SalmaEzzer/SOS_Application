package com.sos.backend.auth.service;

import com.sos.backend.exception.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** In-process throttle; see installation docs for its single-instance limitation. */
@Component
public class LoginAttemptLimiter {
    private static final int MAX_ATTEMPTS = 8;
    private static final long WINDOW_MILLIS = Duration.ofMinutes(15).toMillis();
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttemptLimiter(Clock clock) { this.clock = clock; }

    public void check(String key) {
        long now = clock.millis();
        if (windows.size() > 10_000) windows.entrySet().removeIf(entry -> now - entry.getValue().startedAt > WINDOW_MILLIS);
        Window window = windows.compute(key, (ignored, current) ->
                current == null || now - current.startedAt >= WINDOW_MILLIS ? new Window(now, 0) : current);
        if (window.attempts >= MAX_ATTEMPTS) throw ApiException.rateLimited();
    }

    public void failed(String key) {
        long now = clock.millis();
        windows.compute(key, (ignored, current) -> {
            Window active = current == null || now - current.startedAt >= WINDOW_MILLIS
                    ? new Window(now, 0) : current;
            return new Window(active.startedAt, active.attempts + 1);
        });
    }

    public void succeeded(String key) { windows.remove(key); }

    private record Window(long startedAt, int attempts) { }
}

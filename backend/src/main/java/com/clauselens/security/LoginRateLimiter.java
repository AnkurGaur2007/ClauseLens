package com.clauselens.security;

import com.clauselens.config.AppProperties;
import com.clauselens.exception.ApiException;
import com.clauselens.exception.ErrorCode;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding-window limiter for credential endpoints. Keyed by email + client address so one noisy
 * client cannot lock out an unrelated account. Deliberately in-memory: the deployment is a single
 * API instance, and failures are cheap to retry after the window.
 */
@Component
public class LoginRateLimiter {

    private static final int MAX_TRACKED_KEYS = 10_000;

    private final Map<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();
    private final AppProperties properties;

    public LoginRateLimiter(AppProperties properties) {
        this.properties = properties;
    }

    public void ensureAllowed(String key) {
        Deque<Instant> window = attempts.get(key);
        if (window == null) {
            return;
        }
        Duration windowLength = properties.security().loginWindow();
        Instant cutoff = Instant.now().minus(windowLength);
        synchronized (window) {
            prune(window, cutoff);
            if (window.size() >= properties.security().loginMaxAttempts()) {
                Duration remaining = windowLength.minus(Duration.between(window.peekFirst(), Instant.now()));
                long retryAfter = Math.max(1, remaining.getSeconds());
                throw new ApiException(
                        ErrorCode.RATE_LIMITED,
                        "Too many attempts. Please wait " + retryAfter + " seconds and try again.",
                        Map.of("retryAfterSeconds", retryAfter));
            }
        }
    }

    public void recordFailure(String key) {
        if (attempts.size() > MAX_TRACKED_KEYS) {
            attempts.clear();
        }
        Deque<Instant> window = attempts.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (window) {
            prune(window, Instant.now().minus(properties.security().loginWindow()));
            window.addLast(Instant.now());
        }
    }

    public void reset(String key) {
        attempts.remove(key);
    }

    private void prune(Deque<Instant> window, Instant cutoff) {
        while (!window.isEmpty() && window.peekFirst().isBefore(cutoff)) {
            window.pollFirst();
        }
    }
}

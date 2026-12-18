package com.nexusbank.security;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LoginRateLimiter {
    private static final class AttemptState {
        int failures;
        Instant lockedUntil;
    }

    private final Map<String, AttemptState> attempts = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final int lockoutMinutes;

    public LoginRateLimiter(
            @Value("${nexusbank.security.max-login-attempts:8}") int maxAttempts,
            @Value("${nexusbank.security.lockout-minutes:10}") int lockoutMinutes) {
        this.maxAttempts = maxAttempts;
        this.lockoutMinutes = lockoutMinutes;
    }

    public boolean isBlocked(String key) {
        AttemptState state = attempts.get(normalize(key));
        if (state == null || state.lockedUntil == null) {
            return false;
        }
        if (Instant.now().isAfter(state.lockedUntil)) {
            attempts.remove(normalize(key));
            return false;
        }
        return true;
    }

    public void recordFailure(String key) {
        String normalized = normalize(key);
        attempts.compute(normalized, (k, existing) -> {
            AttemptState state = existing == null ? new AttemptState() : existing;
            state.failures++;
            if (state.failures >= maxAttempts) {
                state.lockedUntil = Instant.now().plus(lockoutMinutes, ChronoUnit.MINUTES);
            }
            return state;
        });
    }

    public void recordSuccess(String key) {
        attempts.remove(normalize(key));
    }

    private String normalize(String key) {
        return key == null ? "" : key.trim().toLowerCase();
    }
}
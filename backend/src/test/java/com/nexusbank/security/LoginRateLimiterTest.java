package com.nexusbank.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LoginRateLimiterTest {
    private final LoginRateLimiter limiter = new LoginRateLimiter(3, 10);

    @Test
    void blocksAfterTheMaximumNumberOfFailures() {
        limiter.recordFailure("a@test");
        limiter.recordFailure("a@test");
        assertThat(limiter.isBlocked("a@test")).isFalse();

        limiter.recordFailure("a@test");
        assertThat(limiter.isBlocked("a@test")).isTrue();
    }

    @Test
    void ignoresCaseAndSpaces() {
        for (int i = 0; i < 3; i++) {
            limiter.recordFailure(" A@Test ");
        }
        assertThat(limiter.isBlocked("a@test")).isTrue();
    }

    @Test
    void successResetsTheCount() {
        limiter.recordFailure("a@test");
        limiter.recordFailure("a@test");
        limiter.recordSuccess("a@test");
        limiter.recordFailure("a@test");

        assertThat(limiter.isBlocked("a@test")).isFalse();
    }
}

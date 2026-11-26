package br.com.eifala.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.eifala.MutableClock;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class LoginAttemptLimiterTest {

    private final MutableClock clock = new MutableClock();
    private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock, 3, Duration.ofMinutes(15), 100);

    @Test
    void allowsAttemptsUntilTheLimitOfRecentFailures() {
        limiter.recordFailure("ana@exemplo.com");
        limiter.recordFailure("ana@exemplo.com");
        assertThat(limiter.retryAfter("ana@exemplo.com")).isEmpty();

        limiter.recordFailure("ana@exemplo.com");

        assertThat(limiter.retryAfter("ana@exemplo.com")).contains(Duration.ofMinutes(15));
    }

    @Test
    void identifiersAreNormalizedSoCaseAndSpacesCannotBypassTheLimit() {
        limiter.recordFailure("Ana@Exemplo.com");
        limiter.recordFailure(" ana@exemplo.com ");
        limiter.recordFailure("ANA@EXEMPLO.COM");

        assertThat(limiter.retryAfter("ana@exemplo.com")).isPresent();
    }

    @Test
    void theLimitIsTemporaryAndSlidesWithTheOldestFailure() {
        limiter.recordFailure("ana@exemplo.com");
        clock.advance(Duration.ofMinutes(5));
        limiter.recordFailure("ana@exemplo.com");
        limiter.recordFailure("ana@exemplo.com");
        assertThat(limiter.retryAfter("ana@exemplo.com")).contains(Duration.ofMinutes(10));

        clock.advance(Duration.ofMinutes(10));

        assertThat(limiter.retryAfter("ana@exemplo.com")).isEmpty();
    }

    @Test
    void successfulLoginClearsTheFailures() {
        limiter.recordFailure("ana@exemplo.com");
        limiter.recordFailure("ana@exemplo.com");

        limiter.reset("ana@exemplo.com");
        limiter.recordFailure("ana@exemplo.com");

        assertThat(limiter.retryAfter("ana@exemplo.com")).isEmpty();
    }

    @Test
    void identifiersAreLimitedIndependently() {
        for (int i = 0; i < 3; i++) {
            limiter.recordFailure("ana@exemplo.com");
        }

        assertThat(limiter.retryAfter("bruno@exemplo.com")).isEmpty();
    }

    @Test
    void memoryStaysBoundedUnderAFloodOfIdentifiers() {
        LoginAttemptLimiter small = new LoginAttemptLimiter(clock, 3, Duration.ofMinutes(15), 10);

        for (int i = 0; i < 1000; i++) {
            small.recordFailure("conta-" + i + "@exemplo.com");
        }

        assertThat(small.trackedAccounts()).isEqualTo(10);
    }
}

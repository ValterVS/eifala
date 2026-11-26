package br.com.eifala.identity.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * In-memory limit of failed logins per account identifier: after {@code maxFailures} failures inside a
 * sliding {@code window}, further attempts for that identifier are refused without checking the
 * password until the oldest failure leaves the window. There is no permanent lock: the worst an
 * attacker can do to a legitimate user is delay them for one window.
 *
 * <p>Applies to any submitted identifier, existing or not, so it reveals nothing about accounts. The
 * identifier is normalized (trimmed, lower-cased) and only its SHA-256 digest is kept in memory.
 * Memory is bounded: at most {@code maxTrackedAccounts} identifiers are tracked; when full, expired
 * entries are dropped first and then the least recently failed one.
 *
 * <p>Limitations (documented in docs/security.md): the state is local to one instance and lost on
 * restart, and client IP addresses are not used because the backend only sees the BFF. A distributed
 * limit and edge protection are required before running several instances or opening to the public.
 */
@Component
public class LoginAttemptLimiter {

    private final Clock clock;
    private final int maxFailures;
    private final Duration window;
    private final int maxTrackedAccounts;
    private final LinkedHashMap<String, Deque<Instant>> failures = new LinkedHashMap<>(16, 0.75f, true);

    public LoginAttemptLimiter(Clock clock,
            @Value("${eifala.security.login-rate-limit.max-failures:5}") int maxFailures,
            @Value("${eifala.security.login-rate-limit.window:15m}") Duration window,
            @Value("${eifala.security.login-rate-limit.max-tracked-accounts:10000}") int maxTrackedAccounts) {
        if (maxFailures < 1 || maxTrackedAccounts < 1 || window.isNegative() || window.isZero()) {
            throw new IllegalArgumentException("invalid login rate limit configuration");
        }
        this.clock = clock;
        this.maxFailures = maxFailures;
        this.window = window;
        this.maxTrackedAccounts = maxTrackedAccounts;
    }

    /** How long the identifier must wait before the next attempt; empty when an attempt is allowed. */
    public synchronized Optional<Duration> retryAfter(String accountIdentifier) {
        Instant now = clock.instant();
        Deque<Instant> recent = failures.get(key(accountIdentifier));
        if (recent == null) {
            return Optional.empty();
        }
        dropExpired(recent, now);
        if (recent.size() < maxFailures) {
            return Optional.empty();
        }
        Duration wait = Duration.between(now, recent.peekFirst().plus(window));
        return Optional.of(wait.isNegative() ? Duration.ZERO : wait);
    }

    public synchronized void recordFailure(String accountIdentifier) {
        Instant now = clock.instant();
        String key = key(accountIdentifier);
        Deque<Instant> recent = failures.get(key);
        if (recent == null) {
            makeRoom(now);
            recent = new ArrayDeque<>();
            failures.put(key, recent);
        }
        dropExpired(recent, now);
        recent.addLast(now);
        while (recent.size() > maxFailures) {
            recent.removeFirst();
        }
    }

    /** Clears the failures of an identifier after a successful login. */
    public synchronized void reset(String accountIdentifier) {
        failures.remove(key(accountIdentifier));
    }

    synchronized int trackedAccounts() {
        return failures.size();
    }

    private void makeRoom(Instant now) {
        if (failures.size() < maxTrackedAccounts) {
            return;
        }
        failures.values().removeIf(recent -> {
            dropExpired(recent, now);
            return recent.isEmpty();
        });
        if (failures.size() >= maxTrackedAccounts) {
            // Access order: the first entry is the one least recently touched.
            failures.remove(failures.keySet().iterator().next());
        }
    }

    private void dropExpired(Deque<Instant> recent, Instant now) {
        Instant threshold = now.minus(window);
        while (!recent.isEmpty() && !recent.peekFirst().isAfter(threshold)) {
            recent.removeFirst();
        }
    }

    private static String key(String accountIdentifier) {
        String normalized = accountIdentifier == null ? "" : accountIdentifier.strip().toLowerCase(Locale.ROOT);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(normalized.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}

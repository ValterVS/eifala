package br.com.eifala.identity.domain;

import static br.com.eifala.shared.domain.DomainChecks.requireId;
import static br.com.eifala.shared.domain.DomainChecks.requireNonNull;
import static br.com.eifala.shared.domain.DomainChecks.requireNotBefore;
import static br.com.eifala.shared.domain.DomainChecks.requireText;

import java.time.Instant;
import java.util.UUID;

/**
 * Password credential of a user, kept apart from {@link User}. Holds only an encoded hash produced by
 * the configured password encoder, which names its algorithm and parameters ({@code {id}...}), so the
 * hashing scheme can evolve without ambiguity. Never holds a plain password.
 *
 * <p>The hash must never reach logs, DTOs or HTTP responses: {@link #toString()} omits it.
 */
public record PasswordCredential(UUID userId, String passwordHash, Instant createdAt, Instant updatedAt) {

    public PasswordCredential {
        requireId(userId, "userId");
        requireText(passwordHash, "passwordHash");
        if (!passwordHash.startsWith("{")) {
            throw new IllegalArgumentException("passwordHash must name its encoding algorithm");
        }
        requireNonNull(createdAt, "createdAt");
        requireNotBefore(updatedAt, "updatedAt", createdAt, "createdAt");
    }

    public static PasswordCredential create(UUID userId, String passwordHash, Instant createdAt) {
        return new PasswordCredential(userId, passwordHash, createdAt, createdAt);
    }

    @Override
    public String toString() {
        return "PasswordCredential[userId=" + userId + ", passwordHash=redacted]";
    }
}

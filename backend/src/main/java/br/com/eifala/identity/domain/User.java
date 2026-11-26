package br.com.eifala.identity.domain;

import static br.com.eifala.shared.domain.DomainChecks.requireId;
import static br.com.eifala.shared.domain.DomainChecks.requireNonNull;
import static br.com.eifala.shared.domain.DomainChecks.requireNotBefore;
import static br.com.eifala.shared.domain.DomainChecks.requireText;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Global identity of a person who can access Ei, fala!. A user is not tied to a workspace: access
 * to companies is granted by workspace memberships. Credentials are deliberately not part of this
 * class, so the public representation of a user never carries a password hash.
 *
 * <p>Transitions: {@link #deactivate} requires {@code ACTIVE}; {@link #reactivate} requires
 * {@code INACTIVE}. Inactive users cannot authenticate and their sessions stop authorizing requests.
 */
public final class User {

    public static final int MAX_DISPLAY_NAME_LENGTH = 100;

    private final UUID id;
    private final EmailAddress email;
    private final Instant createdAt;
    private String displayName;
    private UserStatus status;
    private Instant updatedAt;

    private User(UUID id, EmailAddress email, String displayName, UserStatus status, Instant createdAt,
            Instant updatedAt) {
        this.id = requireId(id, "id");
        this.email = requireNonNull(email, "email");
        this.displayName = requireDisplayName(displayName);
        this.status = requireNonNull(status, "status");
        this.createdAt = requireNonNull(createdAt, "createdAt");
        this.updatedAt = requireNotBefore(updatedAt, "updatedAt", createdAt, "createdAt");
    }

    /** Creates a new, active user. */
    public static User create(UUID id, EmailAddress email, String displayName, Instant createdAt) {
        return new User(id, email, displayName, UserStatus.ACTIVE, createdAt, createdAt);
    }

    /** Reconstitutes a user from previously stored state, validating every invariant. */
    public static User restore(UUID id, EmailAddress email, String displayName, UserStatus status,
            Instant createdAt, Instant updatedAt) {
        return new User(id, email, displayName, status, createdAt, updatedAt);
    }

    public void rename(String newDisplayName, Instant at) {
        String validName = requireDisplayName(newDisplayName);
        Instant validAt = requireNotBefore(at, "at", updatedAt, "updatedAt");
        this.displayName = validName;
        this.updatedAt = validAt;
    }

    public void deactivate(Instant at) {
        changeStatus(UserStatus.ACTIVE, UserStatus.INACTIVE, at);
    }

    public void reactivate(Instant at) {
        changeStatus(UserStatus.INACTIVE, UserStatus.ACTIVE, at);
    }

    private void changeStatus(UserStatus expected, UserStatus target, Instant at) {
        Instant validAt = requireNotBefore(at, "at", updatedAt, "updatedAt");
        if (status != expected) {
            throw new IllegalStateException("User must be " + expected + " to become " + target);
        }
        this.status = target;
        this.updatedAt = validAt;
    }

    private static String requireDisplayName(String displayName) {
        String valid = requireText(displayName, "displayName");
        if (valid.codePointCount(0, valid.length()) > MAX_DISPLAY_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "displayName must have at most " + MAX_DISPLAY_NAME_LENGTH + " characters");
        }
        return valid;
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public UUID id() {
        return id;
    }

    public EmailAddress email() {
        return email;
    }

    public String displayName() {
        return displayName;
    }

    public UserStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof User user && id.equals(user.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    /** Never includes the e-mail address or the display name. */
    @Override
    public String toString() {
        return "User[id=" + id + ", status=" + status + "]";
    }
}

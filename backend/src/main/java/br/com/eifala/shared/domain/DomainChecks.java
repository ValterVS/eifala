package br.com.eifala.shared.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Validation helpers shared by every domain module.
 *
 * <p>Convention: invalid arguments raise {@link IllegalArgumentException}; operations that are
 * incompatible with the current state raise {@link IllegalStateException}. Messages name the
 * offending field but never include its value, so personal data does not leak into logs.
 */
public final class DomainChecks {

    private static final UUID NIL_UUID = new UUID(0L, 0L);

    private DomainChecks() {
    }

    public static <T> T requireNonNull(T value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }

    /** Requires a present, non-nil identifier. */
    public static UUID requireId(UUID id, String field) {
        requireNonNull(id, field);
        if (NIL_UUID.equals(id)) {
            throw new IllegalArgumentException(field + " must not be the nil UUID");
        }
        return id;
    }

    /** Requires non-blank text and returns it without leading or trailing whitespace. */
    public static String requireText(String value, String field) {
        return requireNonBlank(value, field).strip();
    }

    /** Requires non-blank text and returns it exactly as received. */
    public static String requireNonBlank(String value, String field) {
        requireNonNull(value, field);
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }

    /** Normalizes optional text: blank becomes {@code null}, anything else is stripped. */
    public static String optionalText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    /** Requires {@code instant} to be present and not earlier than {@code reference}. */
    public static Instant requireNotBefore(Instant instant, String field, Instant reference, String referenceField) {
        requireNonNull(instant, field);
        if (instant.isBefore(reference)) {
            throw new IllegalArgumentException(field + " must not be before " + referenceField);
        }
        return instant;
    }

    /**
     * Requires two objects to belong to the same workspace. This is an in-memory consistency check
     * only; it is not an authorization mechanism.
     */
    public static void requireSameWorkspace(UUID expectedWorkspaceId, UUID actualWorkspaceId, String subject) {
        if (!expectedWorkspaceId.equals(actualWorkspaceId)) {
            throw new IllegalArgumentException(subject + " belongs to a different workspace");
        }
    }
}

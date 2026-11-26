package br.com.eifala.identity.domain;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Normalized e-mail address used as the global login identifier of a {@link User}.
 *
 * <p>Normalization: surrounding whitespace is removed and the whole address is lower-cased with
 * {@link Locale#ROOT}. Only printable ASCII is accepted, so lower-casing is identical in Java and in
 * PostgreSQL and the database enforces the same rule. Internationalized addresses are not supported
 * yet. Validation is structural only; deliverability is never checked here.
 *
 * <p>The value is personal data: it never appears in exception messages or {@link #toString()}.
 */
public record EmailAddress(String value) {

    public static final int MAX_LENGTH = 254;

    /** One {@code @} separating two non-empty parts of printable ASCII without spaces. */
    private static final Pattern SHAPE = Pattern.compile("[\\x21-\\x3F\\x41-\\x7E]+@[\\x21-\\x3F\\x41-\\x7E]+");

    public EmailAddress {
        if (value == null) {
            throw new IllegalArgumentException("email is required");
        }
        value = value.strip().toLowerCase(Locale.ROOT);
        if (value.isEmpty() || value.length() > MAX_LENGTH || !SHAPE.matcher(value).matches()) {
            throw new IllegalArgumentException("email has an invalid format");
        }
    }

    /** Normalizes the given address; equivalent to the constructor. */
    public static EmailAddress of(String value) {
        return new EmailAddress(value);
    }

    @Override
    public String toString() {
        return "EmailAddress[redacted]";
    }
}

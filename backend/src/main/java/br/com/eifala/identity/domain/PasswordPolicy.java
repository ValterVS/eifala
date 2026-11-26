package br.com.eifala.identity.domain;

import java.text.Normalizer;

/**
 * Rules for passwords chosen by users, following NIST SP 800-63B and OWASP guidance: length matters,
 * arbitrary composition rules are not imposed.
 *
 * <ul>
 *   <li>Passwords are normalized with Unicode NFKC before validation and before hashing or verifying,
 *       so the same visible password always produces the same hash input, whatever the keyboard or
 *       operating system.</li>
 *   <li>Length is counted in Unicode code points after normalization: at least {@value #MIN_LENGTH}
 *       and at most {@value #MAX_LENGTH}. The upper bound limits hashing cost; nothing is ever
 *       truncated.</li>
 *   <li>Any character is allowed, including spaces, except the NUL character.</li>
 * </ul>
 *
 * <p>Messages never contain the password.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 128;

    private static final char NUL = 0;

    private PasswordPolicy() {
    }

    /** Normalizes a password exactly as it is done for hashing; does not validate its length. */
    public static String normalize(String password) {
        if (password == null) {
            throw new IllegalArgumentException("password is required");
        }
        return Normalizer.normalize(password, Normalizer.Form.NFKC);
    }

    /** Normalizes and validates a new password, returning the exact value that must be hashed. */
    public static String requireAcceptable(String password) {
        String normalized = normalize(password);
        int length = normalized.codePointCount(0, normalized.length());
        if (length < MIN_LENGTH || length > MAX_LENGTH) {
            throw new IllegalArgumentException(
                    "password must have between " + MIN_LENGTH + " and " + MAX_LENGTH + " characters");
        }
        if (normalized.indexOf(NUL) >= 0) {
            throw new IllegalArgumentException("password must not contain the NUL character");
        }
        return normalized;
    }

    /** Whether a submitted password could possibly be valid; longer input is never hashed. */
    public static boolean withinMaximumLength(String normalizedPassword) {
        return normalizedPassword.codePointCount(0, normalizedPassword.length()) <= MAX_LENGTH;
    }
}

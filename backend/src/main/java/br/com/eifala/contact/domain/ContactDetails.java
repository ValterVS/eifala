package br.com.eifala.contact.domain;

import static br.com.eifala.shared.domain.DomainChecks.optionalText;

import java.util.regex.Pattern;

/**
 * Optional, personal details known about a contact. Every component may be {@code null}:
 * a contact can exist before anything about the person is known. Blank values are normalized
 * to {@code null} and surrounding whitespace is removed.
 *
 * <p>Validation is intentionally structural only (no international phone parsing, no e-mail
 * deliverability). Values are never included in exception messages or {@link #toString()}.
 */
public record ContactDetails(String displayName, String phoneNumber, String email) {

    private static final int MAX_PHONE_DIGITS = 15; // E.164 upper bound
    private static final int MAX_EMAIL_LENGTH = 254;
    private static final Pattern PHONE_CHARACTERS = Pattern.compile("\\+?[0-9 ().-]+");
    private static final Pattern EMAIL_SHAPE = Pattern.compile("[^@\\s]+@[^@\\s]+");

    public ContactDetails {
        displayName = optionalText(displayName, "displayName");
        phoneNumber = optionalText(phoneNumber, "phoneNumber");
        email = optionalText(email, "email");
        validatePhoneNumber(phoneNumber);
        validateEmail(email);
    }

    public static ContactDetails empty() {
        return new ContactDetails(null, null, null);
    }

    public boolean isEmpty() {
        return displayName == null && phoneNumber == null && email == null;
    }

    private static void validatePhoneNumber(String phoneNumber) {
        if (phoneNumber == null) {
            return;
        }
        long digits = phoneNumber.chars().filter(Character::isDigit).count();
        if (!PHONE_CHARACTERS.matcher(phoneNumber).matches() || digits == 0 || digits > MAX_PHONE_DIGITS) {
            throw new IllegalArgumentException("phoneNumber has an invalid format");
        }
    }

    private static void validateEmail(String email) {
        if (email == null) {
            return;
        }
        if (email.length() > MAX_EMAIL_LENGTH || !EMAIL_SHAPE.matcher(email).matches()) {
            throw new IllegalArgumentException("email has an invalid format");
        }
    }

    /** Reports only which details are present, never their values. */
    @Override
    public String toString() {
        return "ContactDetails[displayName=" + presence(displayName)
                + ", phoneNumber=" + presence(phoneNumber)
                + ", email=" + presence(email) + "]";
    }

    private static String presence(String value) {
        return value == null ? "absent" : "present";
    }
}

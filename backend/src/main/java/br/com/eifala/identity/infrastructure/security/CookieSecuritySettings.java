package br.com.eifala.identity.infrastructure.security;

import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/**
 * Validated settings of the session and CSRF cookies, checked once at startup so that an inconsistent or
 * insecure combination stops the application instead of silently weakening the cookies:
 * <ul>
 *   <li>a {@code __Host-} or {@code __Secure-} name requires {@code Secure} (browsers reject the cookie
 *       otherwise, so every login would silently fail);</li>
 *   <li>{@code Secure} may only be disabled by the {@code local} profile (plain-HTTP development), and
 *       then the name must not carry a secure prefix;</li>
 *   <li>the name must be a valid cookie token.</li>
 * </ul>
 * The session cookie never has a {@code Domain} attribute and always uses {@code Path=/}, which the
 * {@code __Host-} prefix also requires.
 */
record CookieSecuritySettings(String sessionCookieName, boolean secure) {

    static final String LOCAL_PROFILE = "local";

    private static final Pattern COOKIE_TOKEN = Pattern.compile("[A-Za-z0-9!#$%&'*+.^_`|~-]{1,64}");
    private static final Set<String> SECURE_PREFIXES = Set.of("__Host-", "__Secure-");

    CookieSecuritySettings {
        if (sessionCookieName == null || !COOKIE_TOKEN.matcher(sessionCookieName).matches()) {
            throw new IllegalStateException("eifala.security.session.cookie-name must be a valid cookie name");
        }
    }

    /**
     * @throws IllegalStateException when the combination is insecure or would be rejected by browsers
     */
    static CookieSecuritySettings validated(String sessionCookieName, boolean secure, Environment environment) {
        CookieSecuritySettings settings = new CookieSecuritySettings(sessionCookieName, secure);
        boolean securePrefix = SECURE_PREFIXES.stream().anyMatch(sessionCookieName::startsWith);
        if (!secure && securePrefix) {
            throw new IllegalStateException("Session cookie '" + sessionCookieName
                    + "' uses a secure prefix but eifala.security.cookies.secure is false: browsers would reject it");
        }
        if (!secure && !environment.acceptsProfiles(Profiles.of(LOCAL_PROFILE))) {
            throw new IllegalStateException("eifala.security.cookies.secure=false is only allowed in the '"
                    + LOCAL_PROFILE + "' profile (plain-HTTP development)");
        }
        return settings;
    }
}

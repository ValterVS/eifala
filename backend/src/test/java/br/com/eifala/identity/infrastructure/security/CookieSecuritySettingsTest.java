package br.com.eifala.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * Startup validation of the session and CSRF cookie settings: production can never run with local,
 * insecure values, and a {@code __Host-} cookie can never be configured without {@code Secure}.
 */
class CookieSecuritySettingsTest {

    private final SecurityConfiguration configuration = new SecurityConfiguration();

    @Test
    void productionDefaultsAreSecureHostOnlyCookies() {
        CookieSecuritySettings settings = CookieSecuritySettings.validated("__Host-eifala_session", true, production());

        assertThat(settings.secure()).isTrue();
        assertThat(settings.sessionCookieName()).isEqualTo("__Host-eifala_session");
    }

    @Test
    void localProfileMayUsePlainHttpCookiesWithoutTheSecurePrefix() {
        CookieSecuritySettings settings = CookieSecuritySettings.validated("eifala_session", false, local());

        assertThat(settings.secure()).isFalse();
    }

    @Test
    void insecureCookiesAreRejectedOutsideTheLocalProfile() {
        assertThatThrownBy(() -> CookieSecuritySettings.validated("eifala_session", false, production()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("only allowed in the 'local' profile");
        assertThatThrownBy(() -> CookieSecuritySettings.validated("eifala_session", false,
                new MockEnvironment().withProperty("x", "y")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void securePrefixesRequireTheSecureAttributeEvenLocally() {
        assertThatThrownBy(() -> CookieSecuritySettings.validated("__Host-eifala_session", false, local()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("secure prefix");
        assertThatThrownBy(() -> CookieSecuritySettings.validated("__Secure-eifala_session", false, local()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cookieNameMustBeAValidToken() {
        for (String invalid : new String[] { "", " ", "eifala session", "a;b", "a=b", "x".repeat(65) }) {
            assertThatThrownBy(() -> CookieSecuritySettings.validated(invalid, true, production()))
                    .isInstanceOf(IllegalStateException.class);
        }
        assertThatThrownBy(() -> CookieSecuritySettings.validated(null, true, production()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void serializerAppliesTheValidatedSettings() {
        CookieSerializer serializer = configuration.sessionCookieSerializer(
                CookieSecuritySettings.validated("__Host-eifala_session", true, production()));

        assertThat(serializer).isInstanceOf(DefaultCookieSerializer.class);
        assertThat(serializer).hasFieldOrPropertyWithValue("cookieName", "__Host-eifala_session")
                .hasFieldOrPropertyWithValue("useSecureCookie", true)
                .hasFieldOrPropertyWithValue("useHttpOnlyCookie", true)
                .hasFieldOrPropertyWithValue("cookiePath", "/")
                .hasFieldOrPropertyWithValue("domainName", null)
                .hasFieldOrPropertyWithValue("sameSite", "Lax");
    }

    private static MockEnvironment production() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");
        return environment;
    }

    private static MockEnvironment local() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("local");
        return environment;
    }
}

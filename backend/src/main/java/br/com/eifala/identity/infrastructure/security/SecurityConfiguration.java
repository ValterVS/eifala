package br.com.eifala.identity.infrastructure.security;

import br.com.eifala.identity.application.SecurityAudit;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.platform.web.ApiProblems;
import jakarta.servlet.DispatcherType;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.session.config.SessionRepositoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.support.GenericConversionService;
import org.springframework.core.env.Environment;
import org.springframework.core.serializer.support.DeserializingConverter;
import org.springframework.core.serializer.support.SerializingConverter;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * Spring Security setup for the browser API used through the Next.js BFF:
 * <ul>
 *   <li>deny by default: only the endpoints listed here are public; everything else needs a session;</li>
 *   <li>server-side sessions (Spring Session JDBC) identified by an HttpOnly cookie; no JWT, no form
 *       login, no HTTP Basic, no saved requests, no redirects: API errors are Problem Details;</li>
 *   <li>CSRF on every state-changing request (login and logout included), with the token in a cookie
 *       readable by the frontend and sent back in the {@code X-XSRF-TOKEN} header;</li>
 *   <li>passwords hashed with Argon2id behind a {@link DelegatingPasswordEncoder}.</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
class SecurityConfiguration {

    static final String LOGIN_PATH = "/api/v1/auth/login";
    static final String LOGOUT_PATH = "/api/v1/auth/logout";
    static final String CSRF_PATH = "/api/v1/auth/csrf";
    static final String CSRF_COOKIE = "XSRF-TOKEN";
    static final String CSRF_HEADER = "X-XSRF-TOKEN";

    /** Identifier of the current hashing scheme inside the stored hash ({argon2}...). */
    private static final String PASSWORD_ENCODING_ID = "argon2";

    @Bean
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, CookieCsrfTokenRepository csrfTokenRepository,
            SecurityContextRepository securityContextRepository, UserRepository users, SecurityAudit audit,
            Clock clock, @Value("${eifala.security.session.absolute-timeout:12h}") Duration absoluteTimeout,
            @Value("${springdoc.api-docs.enabled:false}") boolean apiDocsEnabled) throws Exception {
        http
                .authorizeHttpRequests(requests -> {
                    requests.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
                    requests.requestMatchers(HttpMethod.GET, "/api/v1/info").permitAll();
                    requests.requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll();
                    requests.requestMatchers(HttpMethod.GET, CSRF_PATH).permitAll();
                    requests.requestMatchers(HttpMethod.POST, LOGIN_PATH, LOGOUT_PATH).permitAll();
                    if (apiDocsEnabled) {
                        requests.requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**",
                                "/swagger-ui.html", "/swagger-ui/**").permitAll();
                    }
                    requests.anyRequest().authenticated();
                })
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository))
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                .sessionManagement(sessions -> sessions
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(fixation -> fixation.newSession()))
                .requestCache(cache -> cache.disable())
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout
                        .logoutUrl(LOGOUT_PATH)
                        .addLogoutHandler(new AuditingLogoutHandler(audit))
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, failure) -> ApiProblems.write(response,
                                HttpStatus.UNAUTHORIZED, "authentication-required", "Autenticação necessária",
                                "Entre com sua conta para continuar."))
                        .accessDeniedHandler((request, response, denied) -> {
                            if (denied instanceof CsrfException) {
                                ApiProblems.write(response, HttpStatus.FORBIDDEN, "csrf", "Requisição recusada",
                                        "Token de proteção ausente ou inválido. Recarregue a página e tente novamente.");
                            } else {
                                ApiProblems.write(response, HttpStatus.FORBIDDEN, "access-denied", "Acesso negado",
                                        "Você não tem permissão para esta operação.");
                            }
                        }))
                .addFilterAfter(new SessionValidationFilter(users, audit, clock, absoluteTimeout),
                        SecurityContextHolderFilter.class);
        return http.build();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        HttpSessionSecurityContextRepository repository = new HttpSessionSecurityContextRepository();
        repository.setDisableUrlRewriting(true);
        return repository;
    }

    /**
     * CSRF token cookie: readable by the frontend (it must copy it into a header), scoped to the host,
     * SameSite=Lax and Secure outside local development.
     */
    @Bean
    CookieCsrfTokenRepository csrfTokenRepository(CookieSecuritySettings cookieSettings) {
        CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repository.setCookieName(CSRF_COOKIE);
        repository.setHeaderName(CSRF_HEADER);
        repository.setCookiePath("/");
        repository.setCookieCustomizer(cookie -> cookie.secure(cookieSettings.secure()).sameSite("Lax"));
        return repository;
    }

    /** Cookie settings, validated at startup: an insecure or inconsistent combination stops the application. */
    @Bean
    CookieSecuritySettings cookieSecuritySettings(
            @Value("${eifala.security.session.cookie-name:__Host-eifala_session}") String cookieName,
            @Value("${eifala.security.cookies.secure:true}") boolean secure, Environment environment) {
        return CookieSecuritySettings.validated(cookieName, secure, environment);
    }

    /**
     * Session cookie, defined explicitly so that every environment (including tests without an embedded
     * server) uses the same settings: HttpOnly, SameSite=Lax, Path=/, no Domain (host-only), no Max-Age
     * (ends with the browser session; the server enforces the real limits), Secure outside local
     * development. In production its name carries the {@code __Host-} prefix (see {@link CookieSecuritySettings}).
     */
    @Bean
    CookieSerializer sessionCookieSerializer(CookieSecuritySettings cookieSettings) {
        DefaultCookieSerializer serializer = new DefaultCookieSerializer();
        serializer.setCookieName(cookieSettings.sessionCookieName());
        serializer.setCookiePath("/");
        serializer.setUseHttpOnlyCookie(true);
        serializer.setUseSecureCookie(cookieSettings.secure());
        serializer.setSameSite("Lax");
        return serializer;
    }

    @Bean
    CsrfAuthenticationStrategy csrfAuthenticationStrategy(CookieCsrfTokenRepository csrfTokenRepository) {
        return new CsrfAuthenticationStrategy(csrfTokenRepository);
    }

    /**
     * Argon2id with the OWASP minimum profile (19 MiB memory, 2 iterations, parallelism 1, 16-byte salt,
     * 32-byte hash). The stored value names the scheme and its parameters, so they can be raised later
     * and old hashes still verify. Raw passwords are NFKC-normalized first.
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        Argon2PasswordEncoder argon2 = new Argon2PasswordEncoder(16, 32, 1, 19 * 1024, 2);
        return new NormalizingPasswordEncoder(new DelegatingPasswordEncoder(PASSWORD_ENCODING_ID,
                Map.of(PASSWORD_ENCODING_ID, argon2)));
    }

    /**
     * Only one provider. Account status is checked after the password, so an inactive account costs the
     * same time as any other failure and is reported with the same generic error.
     */
    @Bean
    AuthenticationManager authenticationManager(AccountUserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        provider.setPreAuthenticationChecks(user -> {
        });
        provider.setPostAuthenticationChecks(user -> {
            if (!user.isEnabled()) {
                throw new DisabledException("account disabled");
            }
        });
        return new ProviderManager(provider);
    }

    /** Restricts Java deserialization of session attributes to an allow-list of classes. */
    @Bean
    SessionRepositoryCustomizer<JdbcIndexedSessionRepository> restrictedSessionSerialization() {
        return repository -> {
            GenericConversionService conversion = new GenericConversionService();
            conversion.addConverter(Object.class, byte[].class, new SerializingConverter());
            conversion.addConverter(byte[].class, Object.class, new DeserializingConverter(
                    new RestrictedSessionDeserializer(SecurityConfiguration.class.getClassLoader())));
            repository.setConversionService(conversion);
        };
    }
}

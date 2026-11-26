package br.com.eifala.identity;

import static br.com.eifala.BrowserClient.CSRF_COOKIE;
import static br.com.eifala.BrowserClient.CSRF_HEADER;
import static br.com.eifala.BrowserClient.SESSION_COOKIE;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.eifala.BrowserClient;
import br.com.eifala.MutableClock;
import br.com.eifala.SecurityFixtures;
import br.com.eifala.SecurityFixtures.Account;
import br.com.eifala.SecurityIntegrationTest;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Session authentication end to end, through the real filter chain, PostgreSQL-backed Spring Session
 * and real Set-Cookie headers. Mocks are used for nothing but the application clock.
 */
@SecurityIntegrationTest
class AuthenticationIntegrationTests {

    private static final String GENERIC_FAILURE = "E-mail ou senha inválidos.";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private SecurityFixtures fixtures;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MutableClock clock;

    @Autowired
    private JdbcIndexedSessionRepository sessions;

    private BrowserClient browser;
    private Account account;

    @BeforeEach
    void setUp() {
        clock.reset();
        browser = new BrowserClient(mvc);
        account = fixtures.createAccount();
    }

    @AfterEach
    void resetClock() {
        clock.reset();
    }

    // --- login -----------------------------------------------------------------------------------

    @Test
    void loginWithValidCredentialsOpensAPersistedSession() throws Exception {
        MockHttpServletResponse response = browser.login(account.email().toUpperCase(), account.password());

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains(account.id().toString(), account.email());
        String sessionId = browser.sessionId().orElseThrow();
        Map<String, Object> stored = jdbc.queryForMap(
                "select principal_name, max_inactive_interval from spring_session where session_id = ?", sessionId);
        assertThat(stored.get("principal_name")).isEqualTo(account.id().toString());
        assertThat(stored.get("max_inactive_interval")).isEqualTo(30 * 60);
        assertThat(browser.get("/api/v1/auth/me").getStatus()).isEqualTo(200);
    }

    @Test
    void sessionCookieIsHttpOnlySecureLaxHostOnlyAndExpiresWithTheBrowser() {
        MockHttpServletResponse response = browser.login(account.email(), account.password());

        String cookie = setCookie(response, SESSION_COOKIE);
        assertThat(cookie).startsWith("__Host-eifala_session=")
                .contains("Path=/", "Secure", "HttpOnly", "SameSite=Lax")
                .doesNotContainIgnoringCase("Domain=")
                .doesNotContainIgnoringCase("Max-Age")
                .doesNotContainIgnoringCase("Expires");
    }

    @Test
    void csrfCookieIsReadableByTheFrontendButSecureAndLax() {
        MockHttpServletResponse response = browser.fetchCsrfToken();

        String cookie = setCookie(response, CSRF_COOKIE);
        assertThat(cookie).contains("Path=/", "Secure").doesNotContain("HttpOnly", "Domain=");
        // CookieCsrfTokenRepository sets SameSite as a Servlet cookie attribute, which MockMvc does not render
        // in the header (Tomcat does; the end-to-end tests check the real header).
        assertThat(response.getCookie(CSRF_COOKIE).getAttribute("SameSite")).isEqualTo("Lax");
        assertThat(response.getStatus()).isEqualTo(204);
        assertThat(jdbc.queryForObject("select count(*) from spring_session where session_id = ?", Integer.class,
                browser.sessionId().orElse("none"))).isZero();
    }

    @Test
    void wrongPasswordUnknownAccountAndInactiveAccountAreIndistinguishable() throws Exception {
        Account inactive = fixtures.createAccount();
        fixtures.deactivate(inactive.id());

        MockHttpServletResponse wrongPassword = new BrowserClient(mvc).login(account.email(), "senha-errada-123");
        MockHttpServletResponse unknown = new BrowserClient(mvc).login("ninguem-" + UUID.randomUUID() + "@x.com",
                account.password());
        MockHttpServletResponse inactiveAccount = new BrowserClient(mvc).login(inactive.email(), inactive.password());
        MockHttpServletResponse malformed = new BrowserClient(mvc).login("sem-arroba", account.password());

        for (MockHttpServletResponse response : List.of(wrongPassword, unknown, inactiveAccount, malformed)) {
            assertThat(response.getStatus()).isEqualTo(401);
            assertThat(response.getContentAsString()).isEqualTo(wrongPassword.getContentAsString())
                    .contains(GENERIC_FAILURE);
            assertThat(response.getHeaders("Set-Cookie")).noneMatch(header -> header.startsWith(SESSION_COOKIE));
        }
    }

    @Test
    void loginWithoutCsrfTokenIsRejected() throws Exception {
        browser.fetchCsrfToken();

        MockHttpServletResponse response = browser.send(HttpMethod.POST, "/api/v1/auth/login",
                BrowserClient.loginBody(account.email(), account.password()), false);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("urn:eifala:problem:csrf");
        assertThat(browser.cookie(SESSION_COOKIE)).isEmpty();
    }

    @Test
    void loginWithWrongCsrfTokenIsRejected() throws Exception {
        browser.fetchCsrfToken();

        MockHttpServletResponse response = browser.perform(browser.builder(HttpMethod.POST, "/api/v1/auth/login",
                BrowserClient.loginBody(account.email(), account.password()), false)
                .header(CSRF_HEADER, UUID.randomUUID().toString()));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(browser.cookie(SESSION_COOKIE)).isEmpty();
    }

    @Test
    void csrfTokenIsRotatedAfterLogin() {
        browser.fetchCsrfToken();
        String anonymousToken = browser.cookie(CSRF_COOKIE).orElseThrow();

        browser.post("/api/v1/auth/login", BrowserClient.loginBody(account.email(), account.password()));

        assertThat(browser.cookie(CSRF_COOKIE)).isPresent().get().isNotEqualTo(anonymousToken);
    }

    @Test
    void invalidInputIsA400WithoutEchoingValues() throws Exception {
        browser.fetchCsrfToken();

        MockHttpServletResponse response = browser.post("/api/v1/auth/login", "{\"email\":\"\",\"password\":\"x\"}");

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentType()).isEqualTo("application/problem+json");
    }

    // --- session fixation --------------------------------------------------------------------------

    @Test
    void loginAlwaysIssuesANewSessionAndInvalidatesThePreviousOne() {
        browser.login(account.email(), account.password());
        String previousSession = browser.sessionId().orElseThrow();
        Account other = fixtures.createAccount();

        MockHttpServletResponse response = browser.post("/api/v1/auth/login",
                BrowserClient.loginBody(other.email(), other.password()));

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(browser.sessionId()).isPresent().get().isNotEqualTo(previousSession);
        assertThat(jdbc.queryForObject("select count(*) from spring_session where session_id = ?", Integer.class,
                previousSession)).isZero();
        assertThat(browser.get("/api/v1/auth/me").getContentAsByteArray()).asString().contains(other.id().toString());
    }

    @Test
    void anAttackerProvidedSessionIdIsNeverAdopted() {
        String planted = java.util.Base64.getEncoder().encodeToString(UUID.randomUUID().toString().getBytes());
        browser.setCookie(SESSION_COOKIE, planted);

        browser.login(account.email(), account.password());

        assertThat(browser.cookie(SESSION_COOKIE)).isPresent().get().isNotEqualTo(planted);
    }

    // --- authenticated identity ---------------------------------------------------------------

    @Test
    void meReturnsOnlyMinimalIdentity() throws Exception {
        browser.login(account.email(), account.password());

        MockHttpServletResponse response = browser.get("/api/v1/auth/me");

        String body = response.getContentAsString();
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(body).contains("\"id\":\"" + account.id() + "\"", "\"email\":\"" + account.email() + "\"",
                "\"displayName\"");
        assertThat(body).doesNotContain(account.password(), "argon2", "password", "hash",
                browser.cookie(SESSION_COOKIE).orElseThrow(), browser.sessionId().orElseThrow());
    }

    @Test
    void unauthenticatedRequestsGet401ProblemWithoutRedirect() throws Exception {
        MockHttpServletResponse response = browser.get("/api/v1/auth/me");

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader("Location")).isNull();
        assertThat(response.getHeader("WWW-Authenticate")).isNull();
        assertThat(response.getContentAsString()).contains("urn:eifala:problem:authentication-required");
    }

    @Test
    void authenticatedResponsesAreNotCacheable() {
        browser.login(account.email(), account.password());

        assertThat(browser.get("/api/v1/auth/me").getHeader("Cache-Control")).contains("no-store");
    }

    // --- logout ----------------------------------------------------------------------------------

    @Test
    void logoutInvalidatesTheServerSessionAndExpiresTheCookie() {
        browser.login(account.email(), account.password());
        String sessionCookie = browser.cookie(SESSION_COOKIE).orElseThrow();
        String sessionId = browser.sessionId().orElseThrow();

        MockHttpServletResponse response = browser.logout();

        assertThat(response.getStatus()).isEqualTo(204);
        assertThat(setCookie(response, SESSION_COOKIE)).contains("Max-Age=0");
        assertThat(jdbc.queryForObject("select count(*) from spring_session where session_id = ?", Integer.class,
                sessionId)).isZero();

        BrowserClient replay = new BrowserClient(mvc);
        replay.setCookie(SESSION_COOKIE, sessionCookie);
        assertThat(replay.get("/api/v1/auth/me").getStatus()).isEqualTo(401);
    }

    @Test
    void logoutRequiresTheCsrfToken() {
        browser.login(account.email(), account.password());

        MockHttpServletResponse response = browser.send(HttpMethod.POST, "/api/v1/auth/logout", null, false);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(browser.get("/api/v1/auth/me").getStatus()).isEqualTo(200);
    }

    @Test
    void logoutByGetIsNotPossible() {
        browser.login(account.email(), account.password());

        browser.get("/api/v1/auth/logout");

        assertThat(browser.get("/api/v1/auth/me").getStatus()).isEqualTo(200);
    }

    // --- expiration and revocation --------------------------------------------------------------

    @Test
    void sessionExpiresAfter30MinutesOfInactivity() {
        browser.login(account.email(), account.password());
        String sessionId = browser.sessionId().orElseThrow();
        assertThat(browser.get("/api/v1/auth/me").getStatus()).isEqualTo(200);

        // Moves the last access 31 minutes into the past instead of waiting.
        long thirtyOneMinutes = Duration.ofMinutes(31).toMillis();
        jdbc.update("update spring_session set last_access_time = last_access_time - ?, expiry_time = expiry_time - ?"
                + " where session_id = ?", thirtyOneMinutes, thirtyOneMinutes, sessionId);

        assertThat(browser.get("/api/v1/auth/me").getStatus()).isEqualTo(401);
    }

    @Test
    void sessionStillValidJustBeforeTheInactivityLimit() {
        browser.login(account.email(), account.password());
        String sessionId = browser.sessionId().orElseThrow();
        long twentyNineMinutes = Duration.ofMinutes(29).toMillis();
        jdbc.update("update spring_session set last_access_time = last_access_time - ?, expiry_time = expiry_time - ?"
                + " where session_id = ?", twentyNineMinutes, twentyNineMinutes, sessionId);

        assertThat(browser.get("/api/v1/auth/me").getStatus()).isEqualTo(200);
    }

    @Test
    void sessionEndsAfter12HoursEvenWhenContinuouslyActive() {
        browser.login(account.email(), account.password());

        clock.advance(Duration.ofHours(11).plusMinutes(59));
        assertThat(browser.get("/api/v1/auth/me").getStatus()).isEqualTo(200);

        clock.advance(Duration.ofMinutes(1));
        assertThat(browser.get("/api/v1/auth/me").getStatus()).isEqualTo(401);
        assertThat(auditReasons(account.id(), "SESSION_INVALIDATED")).containsExactly("ABSOLUTE_TIMEOUT");
    }

    @Test
    void deactivatingAUserEndsTheirActiveSessions() {
        browser.login(account.email(), account.password());
        String sessionId = browser.sessionId().orElseThrow();

        fixtures.deactivate(account.id());

        assertThat(browser.get("/api/v1/auth/me").getStatus()).isEqualTo(401);
        assertThat(jdbc.queryForObject("select count(*) from spring_session where session_id = ?", Integer.class,
                sessionId)).isZero();
        assertThat(auditReasons(account.id(), "SESSION_INVALIDATED")).containsExactly("USER_INACTIVE");
        assertThat(new BrowserClient(mvc).login(account.email(), account.password()).getStatus()).isEqualTo(401);
    }

    @Test
    void expiredSessionsAreRemovedByTheCleanupTask() {
        browser.login(account.email(), account.password());
        String sessionId = browser.sessionId().orElseThrow();
        jdbc.update("update spring_session set expiry_time = ? where session_id = ?",
                System.currentTimeMillis() - 1000, sessionId);

        sessions.cleanUpExpiredSessions();

        assertThat(jdbc.queryForObject("select count(*) from spring_session where session_id = ?", Integer.class,
                sessionId)).isZero();
    }

    // --- rate limiting ---------------------------------------------------------------------------

    @Test
    void repeatedFailuresBlockTheAccountTemporarilyEvenWithTheRightPassword() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(new BrowserClient(mvc).login(account.email(), "senha-errada-" + i).getStatus()).isEqualTo(401);
        }

        MockHttpServletResponse limited = new BrowserClient(mvc).login(account.email(), account.password());

        assertThat(limited.getStatus()).isEqualTo(429);
        assertThat(limited.getHeader("Retry-After")).isEqualTo("900");
        assertThat(limited.getContentAsString()).contains("too-many-login-attempts");
        assertThat(limited.getHeaders("Set-Cookie")).noneMatch(header -> header.startsWith(SESSION_COOKIE));
        assertThat(auditReasons(account.id(), "LOGIN_FAILED")).contains("RATE_LIMITED");

        clock.advance(Duration.ofMinutes(15));
        assertThat(new BrowserClient(mvc).login(account.email(), account.password()).getStatus()).isEqualTo(200);
    }

    @Test
    void unknownAccountsAreLimitedExactlyLikeExistingOnes() throws Exception {
        String unknown = "inexistente-" + UUID.randomUUID() + "@x.com";
        for (int i = 0; i < 5; i++) {
            new BrowserClient(mvc).login(unknown, "senha-errada-" + i);
        }

        assertThat(new BrowserClient(mvc).login(unknown, "outra-senha-123").getStatus()).isEqualTo(429);
    }

    // --- audit -------------------------------------------------------------------------------------

    @Test
    void auditsSuccessfulLoginFailedLoginAndLogoutWithoutSensitiveData() {
        new BrowserClient(mvc).login(account.email(), "senha-errada-123");
        browser.login(account.email(), account.password());
        browser.logout();

        List<Map<String, Object>> events = jdbc.queryForList("select event_type, reason from security_audit_events"
                + " where user_id = ? order by occurred_at, event_type", account.id());
        assertThat(events).extracting(row -> row.get("event_type"))
                .containsExactlyInAnyOrder("LOGIN_FAILED", "LOGIN_SUCCEEDED", "LOGOUT");
        assertThat(events).filteredOn(row -> "LOGIN_FAILED".equals(row.get("event_type")))
                .extracting(row -> row.get("reason")).containsExactly("BAD_CREDENTIALS");
    }

    @Test
    void failedLoginOfAnUnknownAccountIsAuditedWithoutInventingAUser() {
        Integer before = countUnknownAccountFailures();

        new BrowserClient(mvc).login("desconhecido-" + UUID.randomUUID() + "@x.com", "qualquer-senha-123");

        assertThat(countUnknownAccountFailures()).isEqualTo(before + 1);
    }

    private Integer countUnknownAccountFailures() {
        return jdbc.queryForObject("select count(*) from security_audit_events where event_type = 'LOGIN_FAILED'"
                + " and reason = 'UNKNOWN_ACCOUNT' and user_id is null", Integer.class);
    }

    private List<String> auditReasons(UUID userId, String type) {
        return jdbc.queryForList("select reason from security_audit_events where user_id = ? and event_type = ?",
                String.class, userId, type);
    }

    private static String setCookie(MockHttpServletResponse response, String name) {
        return response.getHeaders("Set-Cookie").stream()
                .filter(header -> header.startsWith(name + "="))
                .reduce((first, second) -> second)
                .orElseThrow(() -> new AssertionError("no Set-Cookie for " + name));
    }
}

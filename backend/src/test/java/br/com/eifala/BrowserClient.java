package br.com.eifala;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.servlet.http.Cookie;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Minimal browser emulation over MockMvc for end-to-end security tests: keeps a cookie jar fed by real
 * {@code Set-Cookie} headers (session and CSRF cookies), and echoes the CSRF cookie in the
 * {@code X-XSRF-TOKEN} header like the frontend does. Nothing about the session is faked.
 */
public final class BrowserClient {

    public static final String SESSION_COOKIE = "__Host-eifala_session";
    public static final String CSRF_COOKIE = "XSRF-TOKEN";
    public static final String CSRF_HEADER = "X-XSRF-TOKEN";

    private final MockMvc mvc;
    private final Map<String, String> cookies = new LinkedHashMap<>();

    public BrowserClient(MockMvc mvc) {
        this.mvc = mvc;
    }

    /** Obtains a CSRF cookie and logs in, sending the token. */
    public MockHttpServletResponse login(String email, String password) {
        fetchCsrfToken();
        return send(HttpMethod.POST, "/api/v1/auth/login", loginBody(email, password), true);
    }

    public MockHttpServletResponse fetchCsrfToken() {
        return send(HttpMethod.GET, "/api/v1/auth/csrf", null, false);
    }

    public MockHttpServletResponse get(String path) {
        return send(HttpMethod.GET, path, null, false);
    }

    /** State-changing request carrying the CSRF header taken from the cookie jar. */
    public MockHttpServletResponse post(String path, String json) {
        return send(HttpMethod.POST, path, json, true);
    }

    public MockHttpServletResponse put(String path, String json) {
        return send(HttpMethod.PUT, path, json, true);
    }

    public MockHttpServletResponse logout() {
        return send(HttpMethod.POST, "/api/v1/auth/logout", null, true);
    }

    public MockHttpServletResponse send(HttpMethod method, String path, String json, boolean withCsrfHeader) {
        return perform(builder(method, path, json, withCsrfHeader));
    }

    public MockHttpServletRequestBuilder builder(HttpMethod method, String path, String json, boolean withCsrfHeader) {
        MockHttpServletRequestBuilder builder = request(method, path).accept(MediaType.APPLICATION_JSON);
        if (json != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        if (withCsrfHeader && cookies.containsKey(CSRF_COOKIE)) {
            builder.header(CSRF_HEADER, cookies.get(CSRF_COOKIE));
        }
        if (!cookies.isEmpty()) {
            builder.cookie(cookies.entrySet().stream()
                    .map(entry -> new Cookie(entry.getKey(), entry.getValue()))
                    .toArray(Cookie[]::new));
        }
        return builder;
    }

    public MockHttpServletResponse perform(MockHttpServletRequestBuilder builder) {
        try {
            MockHttpServletResponse response = mvc.perform(builder).andReturn().getResponse();
            storeCookies(response.getHeaders("Set-Cookie"));
            return response;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public Optional<String> cookie(String name) {
        return Optional.ofNullable(cookies.get(name));
    }

    public void setCookie(String name, String value) {
        cookies.put(name, value);
    }

    public void removeCookie(String name) {
        cookies.remove(name);
    }

    /** Value of the cookie in the session store format (Spring Session base64-encodes the id). */
    public Optional<String> sessionId() {
        return cookie(SESSION_COOKIE).map(value -> new String(java.util.Base64.getDecoder().decode(value)));
    }

    private void storeCookies(List<String> setCookieHeaders) {
        for (String header : setCookieHeaders) {
            String nameValue = header.split(";", 2)[0];
            int separator = nameValue.indexOf('=');
            String name = nameValue.substring(0, separator).trim();
            String value = nameValue.substring(separator + 1).trim();
            boolean expired = header.toLowerCase().contains("max-age=0") || value.isEmpty();
            if (expired) {
                cookies.remove(name);
            } else {
                cookies.put(name, value);
            }
        }
    }

    public static String loginBody(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }
}

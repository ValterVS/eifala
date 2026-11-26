package br.com.eifala.identity.infrastructure.security;

import br.com.eifala.identity.application.LoginAttemptLimiter;
import br.com.eifala.identity.application.SecurityAudit;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.identity.domain.EmailAddress;
import br.com.eifala.identity.domain.SecurityEventReason;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Component;

/**
 * Performs an API login with Spring Security's own building blocks: the {@link AuthenticationManager}
 * verifies the credentials, the {@link SecurityContextRepository} stores the result in the server-side
 * session, and the CSRF strategy rotates the CSRF token.
 *
 * <p>Session fixation: any session sent with the login request is invalidated and a brand-new one,
 * with no attributes carried over, is created after successful authentication.
 */
@Component
public class SessionLoginService {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final CsrfAuthenticationStrategy csrfAuthenticationStrategy;
    private final UserRepository users;
    private final SecurityAudit audit;
    private final LoginAttemptLimiter limiter;
    private final Clock clock;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    SessionLoginService(AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository,
            CsrfAuthenticationStrategy csrfAuthenticationStrategy, UserRepository users, SecurityAudit audit,
            LoginAttemptLimiter limiter, Clock clock) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.csrfAuthenticationStrategy = csrfAuthenticationStrategy;
        this.users = users;
        this.audit = audit;
        this.limiter = limiter;
        this.clock = clock;
    }

    /**
     * Authenticates and opens a new session.
     *
     * @return the authenticated user's id
     * @throws InvalidCredentialsException for every kind of failure, without distinction
     * @throws LoginRateLimitedException when the identifier has too many recent failures; the password
     *         is then not checked at all
     */
    public UUID login(String email, String password, HttpServletRequest request, HttpServletResponse response) {
        Optional<Duration> retryAfter = limiter.retryAfter(email);
        if (retryAfter.isPresent()) {
            audit.loginFailed(findUserId(email).orElse(null), SecurityEventReason.RATE_LIMITED);
            throw new LoginRateLimitedException(retryAfter.get());
        }
        Authentication result;
        try {
            result = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(email,
                    password));
        } catch (AuthenticationException failure) {
            limiter.recordFailure(email);
            recordFailure(email, failure);
            throw new InvalidCredentialsException();
        }
        limiter.reset(email);
        UUID userId = ((AccountUserDetails) result.getPrincipal()).userId();
        startSession(userId, request, response);
        audit.loginSucceeded(userId);
        return userId;
    }

    private void startSession(UUID userId, HttpServletRequest request, HttpServletResponse response) {
        HttpSession previous = request.getSession(false);
        if (previous != null) {
            previous.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(SessionAttributes.AUTHENTICATED_AT, clock.millis());

        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(new SessionUser(userId),
                null, List.of());
        SecurityContext context = contextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        contextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        // Replaces the anonymous CSRF token with a new one bound to the authenticated session.
        csrfAuthenticationStrategy.onAuthentication(authentication, request, response);
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (token != null) {
            token.getToken();
        }
    }

    private void recordFailure(String email, AuthenticationException failure) {
        Optional<UUID> existing = findUserId(email);
        SecurityEventReason reason;
        if (existing.isEmpty()) {
            reason = SecurityEventReason.UNKNOWN_ACCOUNT;
        } else if (failure instanceof DisabledException) {
            reason = SecurityEventReason.USER_INACTIVE;
        } else {
            reason = SecurityEventReason.BAD_CREDENTIALS;
        }
        audit.loginFailed(existing.orElse(null), reason);
    }

    private Optional<UUID> findUserId(String email) {
        try {
            return users.findByEmail(EmailAddress.of(email)).map(user -> user.id());
        } catch (IllegalArgumentException invalidEmail) {
            return Optional.empty();
        }
    }

    /** Too many recent failures for the submitted identifier. */
    public static final class LoginRateLimitedException extends RuntimeException {

        private final Duration retryAfter;

        LoginRateLimitedException(Duration retryAfter) {
            super("Too many login attempts");
            this.retryAfter = retryAfter;
        }

        public Duration retryAfter() {
            return retryAfter;
        }
    }

    /** Any login failure. Deliberately carries no detail about the cause. */
    public static final class InvalidCredentialsException extends RuntimeException {

        public InvalidCredentialsException() {
            super("Invalid credentials");
        }
    }
}

package br.com.eifala.identity.infrastructure.security;

import br.com.eifala.identity.application.SecurityAudit;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.identity.domain.SecurityEventReason;
import br.com.eifala.identity.domain.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Re-validates every authenticated session before the request is authorized:
 * <ul>
 *   <li>absolute timeout: a session older than the configured maximum (12 h by default) since login is
 *       invalidated, however active it has been. Inactivity expiry (30 min) is enforced separately by
 *       Spring Session;</li>
 *   <li>the user must still exist and be ACTIVE: deactivating a user ends their sessions on the next
 *       request.</li>
 * </ul>
 * An invalidated session continues as an anonymous request, so protected endpoints answer 401.
 */
final class SessionValidationFilter extends OncePerRequestFilter {

    private final UserRepository users;
    private final SecurityAudit audit;
    private final Clock clock;
    private final Duration absoluteTimeout;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    SessionValidationFilter(UserRepository users, SecurityAudit audit, Clock clock, Duration absoluteTimeout) {
        this.users = users;
        this.audit = audit;
        this.clock = clock;
        this.absoluteTimeout = absoluteTimeout;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = contextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof SessionUser user) {
            invalidityReason(request, user).ifPresent(reason -> {
                invalidate(request);
                audit.sessionInvalidated(user.userId(), reason);
            });
        }
        chain.doFilter(request, response);
    }

    private Optional<SecurityEventReason> invalidityReason(HttpServletRequest request, SessionUser user) {
        HttpSession session = request.getSession(false);
        Object authenticatedAt = session == null ? null : session.getAttribute(SessionAttributes.AUTHENTICATED_AT);
        if (!(authenticatedAt instanceof Long loginMillis)
                || clock.millis() - loginMillis >= absoluteTimeout.toMillis()) {
            return Optional.of(SecurityEventReason.ABSOLUTE_TIMEOUT);
        }
        Optional<User> current = users.findById(user.userId());
        if (current.isEmpty()) {
            return Optional.of(SecurityEventReason.USER_NOT_FOUND);
        }
        if (!current.get().isActive()) {
            return Optional.of(SecurityEventReason.USER_INACTIVE);
        }
        return Optional.empty();
    }

    private void invalidate(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        contextHolder.clearContext();
    }
}

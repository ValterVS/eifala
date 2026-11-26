package br.com.eifala.identity.infrastructure.security;

import br.com.eifala.identity.application.SecurityAudit;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutHandler;

/** Records LOGOUT before Spring Security invalidates the session and clears the security context. */
final class AuditingLogoutHandler implements LogoutHandler {

    private final SecurityAudit audit;

    AuditingLogoutHandler(SecurityAudit audit) {
        this.audit = audit;
    }

    @Override
    public void logout(HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof SessionUser user) {
            audit.logout(user.userId());
        }
    }
}

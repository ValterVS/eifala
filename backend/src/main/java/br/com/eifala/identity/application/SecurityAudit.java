package br.com.eifala.identity.application;

import br.com.eifala.identity.application.port.SecurityAuditLog;
import br.com.eifala.identity.domain.SecurityEvent;
import br.com.eifala.identity.domain.SecurityEventReason;
import br.com.eifala.identity.domain.SecurityEventType;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Records security events. Failed logins are the only events an anonymous client can trigger at will,
 * so they are budgeted per instance and per minute: beyond the budget they are counted and reported in
 * the application log (without personal data) instead of being stored one by one. Every other event
 * is always stored.
 *
 * <p>Audit failures never break the audited operation: they are logged and swallowed.
 */
@Service
public class SecurityAudit {

    private static final Logger log = LoggerFactory.getLogger(SecurityAudit.class);
    private static final Duration BUDGET_WINDOW = Duration.ofMinutes(1);

    private final SecurityAuditLog auditLog;
    private final Clock clock;
    private final int failedLoginBudgetPerMinute;

    private Instant windowStart = Instant.EPOCH;
    private int failedLoginsInWindow;
    private int suppressedInWindow;

    public SecurityAudit(SecurityAuditLog auditLog, Clock clock,
            @Value("${eifala.security.audit.failed-login-events-per-minute:120}") int failedLoginBudgetPerMinute) {
        if (failedLoginBudgetPerMinute < 1) {
            throw new IllegalArgumentException("failedLoginBudgetPerMinute must be positive");
        }
        this.auditLog = auditLog;
        this.clock = clock;
        this.failedLoginBudgetPerMinute = failedLoginBudgetPerMinute;
    }

    public void loginSucceeded(UUID userId) {
        store(SecurityEventType.LOGIN_SUCCEEDED, userId, null, null);
    }

    /** @param userId the account owner when the account exists; {@code null} for unknown accounts */
    public void loginFailed(UUID userId, SecurityEventReason reason) {
        if (withinFailedLoginBudget()) {
            store(SecurityEventType.LOGIN_FAILED, userId, null, reason);
        }
    }

    public void logout(UUID userId) {
        store(SecurityEventType.LOGOUT, userId, null, null);
    }

    public void workspaceSelected(UUID userId, UUID workspaceId) {
        store(SecurityEventType.WORKSPACE_SELECTED, userId, workspaceId, null);
    }

    public void workspaceAccessDenied(UUID userId, UUID workspaceId, SecurityEventReason reason) {
        store(SecurityEventType.WORKSPACE_ACCESS_DENIED, userId, workspaceId, reason);
    }

    public void sessionInvalidated(UUID userId, SecurityEventReason reason) {
        store(SecurityEventType.SESSION_INVALIDATED, userId, null, reason);
    }

    private synchronized boolean withinFailedLoginBudget() {
        Instant now = clock.instant();
        if (!now.isBefore(windowStart.plus(BUDGET_WINDOW))) {
            if (suppressedInWindow > 0) {
                log.warn("Security audit: {} failed-login events were not stored individually in the last window"
                        + " (budget {} per minute)", suppressedInWindow, failedLoginBudgetPerMinute);
            }
            windowStart = now;
            failedLoginsInWindow = 0;
            suppressedInWindow = 0;
        }
        if (failedLoginsInWindow < failedLoginBudgetPerMinute) {
            failedLoginsInWindow++;
            return true;
        }
        suppressedInWindow++;
        return false;
    }

    private void store(SecurityEventType type, UUID userId, UUID workspaceId, SecurityEventReason reason) {
        try {
            auditLog.append(new SecurityEvent(UUID.randomUUID(), type, userId, workspaceId, reason, clock.instant()));
        } catch (RuntimeException e) {
            log.error("Security audit event {} could not be stored", type, e);
        }
    }
}

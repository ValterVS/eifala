package br.com.eifala.identity.application;

import br.com.eifala.identity.application.port.SecurityAuditLog;
import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Applies the preliminary retention policy of the security audit trail: events older than the
 * configured period (180 days by default) are deleted once a day.
 */
@Component
public class SecurityAuditRetention {

    private static final Logger log = LoggerFactory.getLogger(SecurityAuditRetention.class);

    private final SecurityAuditLog auditLog;
    private final Clock clock;
    private final Duration retention;

    public SecurityAuditRetention(SecurityAuditLog auditLog, Clock clock,
            @Value("${eifala.security.audit.retention:180d}") Duration retention) {
        if (retention.isNegative() || retention.isZero()) {
            throw new IllegalArgumentException("retention must be positive");
        }
        this.auditLog = auditLog;
        this.clock = clock;
        this.retention = retention;
    }

    @Scheduled(cron = "${eifala.security.audit.retention-cron:0 30 3 * * *}")
    public int purgeExpiredEvents() {
        int deleted = auditLog.deleteOccurredBefore(clock.instant().minus(retention));
        if (deleted > 0) {
            log.info("Security audit retention removed {} events older than {}", deleted, retention);
        }
        return deleted;
    }
}

package br.com.eifala.identity.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.PersistenceFixtures;
import br.com.eifala.PersistenceIntegrationTest;
import br.com.eifala.identity.application.port.SecurityAuditLog;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.identity.domain.SecurityEvent;
import br.com.eifala.identity.domain.SecurityEventReason;
import br.com.eifala.identity.domain.SecurityEventType;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@PersistenceIntegrationTest
class SecurityAuditLogAdapterTests {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");

    @Autowired
    private SecurityAuditLog auditLog;

    @Autowired
    private UserRepository users;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void storesOnlyTheMinimalEventData() {
        UUID user = PersistenceFixtures.createUser(users, T0).id();
        UUID workspace = UUID.randomUUID();
        UUID id = UUID.randomUUID();

        auditLog.append(new SecurityEvent(id, SecurityEventType.WORKSPACE_ACCESS_DENIED, user, workspace,
                SecurityEventReason.NO_MEMBERSHIP, T0));

        Map<String, Object> row = jdbc.queryForMap("select * from security_audit_events where id = ?", id);
        assertThat(row).containsOnlyKeys("id", "event_type", "user_id", "workspace_id", "reason", "occurred_at");
        assertThat(row.get("event_type")).isEqualTo("WORKSPACE_ACCESS_DENIED");
        assertThat(row.get("reason")).isEqualTo("NO_MEMBERSHIP");
        assertThat(row.get("workspace_id")).isEqualTo(workspace);
    }

    @Test
    void eventsSurviveTheRollbackOfTheAuditedOperation() {
        UUID id = UUID.randomUUID();

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            auditLog.append(new SecurityEvent(id, SecurityEventType.LOGIN_FAILED, null, null,
                    SecurityEventReason.UNKNOWN_ACCOUNT, T0));
            status.setRollbackOnly();
        });

        assertThat(jdbc.queryForObject("select count(*) from security_audit_events where id = ?", Integer.class, id))
                .isEqualTo(1);
    }

    @Test
    void eventsAreImmutable() {
        UUID id = UUID.randomUUID();
        auditLog.append(new SecurityEvent(id, SecurityEventType.LOGIN_FAILED, null, null,
                SecurityEventReason.UNKNOWN_ACCOUNT, T0));

        assertThatThrownBy(() -> jdbc.update("update security_audit_events set reason = 'BAD_CREDENTIALS'"
                + " where id = ?", id)).hasMessageContaining("immutable");
    }

    @Test
    void databaseEnforcesTheSameRulesAsTheDomain() {
        assertThatThrownBy(() -> insertRaw("LOGOUT", null, null, null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_security_audit_events_user_presence");
        assertThatThrownBy(() -> insertRaw("LOGIN_FAILED", null, null, null))
                .hasMessageContaining("ck_security_audit_events_reason_presence");
        assertThatThrownBy(() -> insertRaw("LOGIN_FAILED", null, null, "PASSWORD_WAS_123"))
                .hasMessageContaining("ck_security_audit_events_reason");
        assertThatThrownBy(() -> insertRaw("LOGIN_FAILED", UUID.randomUUID(), null, "BAD_CREDENTIALS"))
                .hasMessageContaining("fk_security_audit_events_user");
    }

    @Test
    void retentionDeletesOnlyEventsOlderThanTheThreshold() {
        UUID old = UUID.randomUUID();
        UUID recent = UUID.randomUUID();
        Instant base = Instant.parse("2001-01-01T00:00:00Z");
        auditLog.append(new SecurityEvent(old, SecurityEventType.LOGIN_FAILED, null, null,
                SecurityEventReason.UNKNOWN_ACCOUNT, base));
        auditLog.append(new SecurityEvent(recent, SecurityEventType.LOGIN_FAILED, null, null,
                SecurityEventReason.UNKNOWN_ACCOUNT, base.plusSeconds(10)));

        int deleted = auditLog.deleteOccurredBefore(base.plusSeconds(5));

        assertThat(deleted).isEqualTo(1);
        assertThat(jdbc.queryForList("select id from security_audit_events where id in (?, ?)", UUID.class, old, recent))
                .containsExactly(recent);
    }

    private void insertRaw(String type, UUID userId, UUID workspaceId, String reason) {
        jdbc.update("insert into security_audit_events (id, event_type, user_id, workspace_id, reason, occurred_at)"
                + " values (?, ?, ?, ?, ?, ?)", UUID.randomUUID(), type, userId, workspaceId, reason, Timestamp.from(T0));
    }
}

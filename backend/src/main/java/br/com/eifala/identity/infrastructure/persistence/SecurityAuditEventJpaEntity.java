package br.com.eifala.identity.infrastructure.persistence;

import br.com.eifala.identity.domain.SecurityEventReason;
import br.com.eifala.identity.domain.SecurityEventType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Persistence representation of {@link br.com.eifala.identity.domain.SecurityEvent}. Append-only. */
@Entity
@Immutable
@Table(name = "security_audit_events")
class SecurityAuditEventJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, updatable = false, length = 32)
    private SecurityEventType type;

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Column(name = "workspace_id", updatable = false)
    private UUID workspaceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", updatable = false, length = 32)
    private SecurityEventReason reason;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected SecurityAuditEventJpaEntity() {
    }

    SecurityAuditEventJpaEntity(UUID id, SecurityEventType type, UUID userId, UUID workspaceId,
            SecurityEventReason reason, Instant occurredAt) {
        this.id = id;
        this.type = type;
        this.userId = userId;
        this.workspaceId = workspaceId;
        this.reason = reason;
        this.occurredAt = occurredAt;
    }
}

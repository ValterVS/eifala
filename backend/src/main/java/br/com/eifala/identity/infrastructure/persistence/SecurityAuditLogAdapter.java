package br.com.eifala.identity.infrastructure.persistence;

import static br.com.eifala.shared.infrastructure.persistence.PersistenceInstants.toStoredPrecision;

import br.com.eifala.identity.application.port.SecurityAuditLog;
import br.com.eifala.identity.domain.SecurityEvent;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * JPA implementation of {@link SecurityAuditLog}. Always uses a new transaction: an audit record of a
 * failed operation must not disappear with the rollback of that operation.
 */
@Repository
@Transactional(propagation = Propagation.REQUIRES_NEW)
class SecurityAuditLogAdapter implements SecurityAuditLog {

    private final EntityManager entityManager;

    SecurityAuditLogAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public void append(SecurityEvent event) {
        entityManager.persist(new SecurityAuditEventJpaEntity(event.id(), event.type(), event.userId(),
                event.workspaceId(), event.reason(), toStoredPrecision(event.occurredAt())));
        entityManager.flush();
    }

    @Override
    public int deleteOccurredBefore(Instant threshold) {
        return entityManager.createQuery("delete from SecurityAuditEventJpaEntity e where e.occurredAt < :threshold")
                .setParameter("threshold", threshold)
                .executeUpdate();
    }
}

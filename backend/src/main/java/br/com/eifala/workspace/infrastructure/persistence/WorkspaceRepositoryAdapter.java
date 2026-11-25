package br.com.eifala.workspace.infrastructure.persistence;

import br.com.eifala.shared.application.AggregateNotFoundException;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.Workspace;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * JPA implementation of {@link WorkspaceRepository}. Each method runs in its own transaction or
 * joins the caller's. Writes are flushed immediately so constraint violations surface here.
 */
@Repository
@Transactional
class WorkspaceRepositoryAdapter implements WorkspaceRepository {

    private final WorkspaceJpaRepository jpaRepository;
    private final EntityManager entityManager;

    WorkspaceRepositoryAdapter(WorkspaceJpaRepository jpaRepository, EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
    }

    @Override
    public void create(Workspace workspace) {
        // persist (never merge): an existing id fails instead of being overwritten.
        entityManager.persist(WorkspaceMapper.toEntity(workspace));
        entityManager.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Workspace> findById(UUID id) {
        return jpaRepository.findById(id).map(WorkspaceMapper::toDomain);
    }

    @Override
    public void update(Workspace workspace) {
        WorkspaceJpaEntity entity = jpaRepository.findById(workspace.id())
                .orElseThrow(() -> new AggregateNotFoundException("Workspace", workspace.id()));
        WorkspaceMapper.copyMutableState(workspace, entity);
        entityManager.flush();
    }
}

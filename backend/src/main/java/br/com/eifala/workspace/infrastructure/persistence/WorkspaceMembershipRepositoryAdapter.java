package br.com.eifala.workspace.infrastructure.persistence;

import br.com.eifala.shared.application.AggregateNotFoundException;
import br.com.eifala.shared.application.PageQuery;
import br.com.eifala.workspace.application.port.AccessibleWorkspace;
import br.com.eifala.workspace.application.port.WorkspaceMembershipRepository;
import br.com.eifala.workspace.domain.MembershipStatus;
import br.com.eifala.workspace.domain.WorkspaceMembership;
import br.com.eifala.workspace.domain.WorkspaceStatus;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** JPA implementation of {@link WorkspaceMembershipRepository}. */
@Repository
@Transactional
class WorkspaceMembershipRepositoryAdapter implements WorkspaceMembershipRepository {

    private final WorkspaceMembershipJpaRepository jpaRepository;
    private final EntityManager entityManager;

    WorkspaceMembershipRepositoryAdapter(WorkspaceMembershipJpaRepository jpaRepository,
            EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
    }

    @Override
    public void create(WorkspaceMembership membership) {
        // persist (never merge): pk_workspace_memberships rejects a second link for the same pair.
        entityManager.persist(WorkspaceMembershipMapper.toEntity(membership));
        entityManager.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<WorkspaceMembership> findByWorkspaceIdAndUserId(UUID workspaceId, UUID userId) {
        return jpaRepository.findByWorkspaceIdAndUserId(workspaceId, userId)
                .map(WorkspaceMembershipMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccessibleWorkspace> findAccessibleByUserId(UUID userId, PageQuery page) {
        return jpaRepository.findAccessible(userId, MembershipStatus.ACTIVE, WorkspaceStatus.ACTIVE,
                        PageRequest.of(page.page(), page.size()))
                .stream()
                .map(WorkspaceMembershipMapper::toAccessibleWorkspace)
                .toList();
    }

    @Override
    public void update(WorkspaceMembership membership) {
        WorkspaceMembershipJpaEntity entity = jpaRepository
                .findByWorkspaceIdAndUserId(membership.workspaceId(), membership.userId())
                .orElseThrow(() -> new AggregateNotFoundException("WorkspaceMembership", membership.userId()));
        WorkspaceMembershipMapper.copyMutableState(membership, entity);
        entityManager.flush();
    }
}

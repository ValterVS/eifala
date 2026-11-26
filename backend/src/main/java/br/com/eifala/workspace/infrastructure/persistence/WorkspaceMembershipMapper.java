package br.com.eifala.workspace.infrastructure.persistence;

import static br.com.eifala.shared.infrastructure.persistence.PersistenceInstants.toStoredPrecision;

import br.com.eifala.workspace.application.port.AccessibleWorkspace;
import br.com.eifala.workspace.domain.WorkspaceMembership;

/** Explicit conversion between memberships and their persistence representation. */
final class WorkspaceMembershipMapper {

    private WorkspaceMembershipMapper() {
    }

    static WorkspaceMembershipJpaEntity toEntity(WorkspaceMembership membership) {
        return new WorkspaceMembershipJpaEntity(membership.workspaceId(), membership.userId(), membership.role(),
                membership.status(), toStoredPrecision(membership.createdAt()),
                toStoredPrecision(membership.updatedAt()));
    }

    /** Reconstitutes through {@link WorkspaceMembership#restore}, so stored data is validated by the domain. */
    static WorkspaceMembership toDomain(WorkspaceMembershipJpaEntity entity) {
        return WorkspaceMembership.restore(entity.getWorkspaceId(), entity.getUserId(), entity.getRole(),
                entity.getStatus(), entity.getCreatedAt(), entity.getUpdatedAt());
    }

    static void copyMutableState(WorkspaceMembership membership, WorkspaceMembershipJpaEntity entity) {
        entity.updateState(membership.role(), membership.status(), toStoredPrecision(membership.updatedAt()));
    }

    static AccessibleWorkspace toAccessibleWorkspace(AccessibleWorkspaceRow row) {
        return new AccessibleWorkspace(row.workspaceId(), row.name(), row.role());
    }
}

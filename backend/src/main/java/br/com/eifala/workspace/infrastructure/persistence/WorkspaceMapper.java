package br.com.eifala.workspace.infrastructure.persistence;

import static br.com.eifala.shared.infrastructure.persistence.PersistenceInstants.toStoredPrecision;

import br.com.eifala.workspace.domain.Workspace;

/** Explicit conversion between the workspace domain model and its persistence representation. */
final class WorkspaceMapper {

    private WorkspaceMapper() {
    }

    static WorkspaceJpaEntity toEntity(Workspace workspace) {
        return new WorkspaceJpaEntity(workspace.id(), workspace.name(), workspace.status(),
                toStoredPrecision(workspace.createdAt()), toStoredPrecision(workspace.updatedAt()));
    }

    /** Reconstitutes through {@link Workspace#restore}, so stored data is validated by the domain. */
    static Workspace toDomain(WorkspaceJpaEntity entity) {
        return Workspace.restore(entity.getId(), entity.getName(), entity.getStatus(), entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void copyMutableState(Workspace workspace, WorkspaceJpaEntity entity) {
        entity.updateState(workspace.name(), workspace.status(), toStoredPrecision(workspace.updatedAt()));
    }
}

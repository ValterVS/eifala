package br.com.eifala.workspace.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/**
 * Spring Data access for workspaces. Extends the marker {@link Repository} so no generic
 * operations (findAll, save, delete) are inherited; only the queries declared here exist.
 */
interface WorkspaceJpaRepository extends Repository<WorkspaceJpaEntity, UUID> {

    Optional<WorkspaceJpaEntity> findById(UUID id);
}

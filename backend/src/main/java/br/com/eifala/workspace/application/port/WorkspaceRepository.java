package br.com.eifala.workspace.application.port;

import br.com.eifala.workspace.domain.Workspace;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence contract for workspaces. Workspaces are the tenant boundary, so they are looked up
 * by their own id. Knowing an id does not authorize access to it.
 */
public interface WorkspaceRepository {

    /**
     * Stores a new workspace. Never overwrites: an existing id raises
     * {@link org.springframework.dao.DataIntegrityViolationException}.
     */
    void create(Workspace workspace);

    Optional<Workspace> findById(UUID id);

    /**
     * Stores the current name, status and updatedAt of an existing workspace.
     *
     * @throws br.com.eifala.shared.application.AggregateNotFoundException if it does not exist
     */
    void update(Workspace workspace);
}

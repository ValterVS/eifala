package br.com.eifala.workspace.application.port;

import br.com.eifala.shared.application.PageQuery;
import br.com.eifala.workspace.domain.WorkspaceMembership;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence contract for workspace memberships. Every lookup names the user explicitly; there is
 * no operation that lists memberships of all users or all workspaces.
 */
public interface WorkspaceMembershipRepository {

    /**
     * Stores a new membership. Never overwrites: an existing (workspaceId, userId) pair raises
     * {@link org.springframework.dao.DataIntegrityViolationException}, also under concurrent creation.
     */
    void create(WorkspaceMembership membership);

    /** Current role and status of the user in the workspace, whatever they are. */
    Optional<WorkspaceMembership> findByWorkspaceIdAndUserId(UUID workspaceId, UUID userId);

    /**
     * Active workspaces in which the user has an active membership, ordered by workspace name and id.
     */
    List<AccessibleWorkspace> findAccessibleByUserId(UUID userId, PageQuery page);

    /**
     * Stores the current role, status and updatedAt of an existing membership.
     *
     * @throws br.com.eifala.shared.application.AggregateNotFoundException if it does not exist
     */
    void update(WorkspaceMembership membership);
}

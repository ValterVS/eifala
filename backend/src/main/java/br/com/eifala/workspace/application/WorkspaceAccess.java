package br.com.eifala.workspace.application;

import br.com.eifala.workspace.domain.WorkspacePermission;
import br.com.eifala.workspace.domain.WorkspaceRole;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * Authorized context of a request: the user, the workspace they may act on and their current role and
 * permissions there. It can only be created by {@link WorkspaceAccessService} after checking the
 * current membership and workspace status in the database; controllers receive it, they never build it
 * from client input. Use cases that touch workspace data must take it as an explicit parameter and scope
 * every query by {@link #workspaceId()}.
 *
 * <p>It reflects the state at the start of the request and is never cached across requests.
 */
public final class WorkspaceAccess {

    private final UUID userId;
    private final UUID workspaceId;
    private final String workspaceName;
    private final WorkspaceRole role;
    private final Set<WorkspacePermission> permissions;

    WorkspaceAccess(UUID userId, UUID workspaceId, String workspaceName, WorkspaceRole role,
            Set<WorkspacePermission> permissions) {
        this.userId = userId;
        this.workspaceId = workspaceId;
        this.workspaceName = workspaceName;
        this.role = role;
        this.permissions = Collections.unmodifiableSet(EnumSet.copyOf(permissions));
    }

    /** @throws WorkspacePermissionDeniedException when the current role does not grant the permission */
    public void require(WorkspacePermission permission) {
        if (!permissions.contains(permission)) {
            throw new WorkspacePermissionDeniedException(permission);
        }
    }

    public boolean has(WorkspacePermission permission) {
        return permissions.contains(permission);
    }

    /**
     * Checks that a workspace id named by a request (for example in a URL) is the authorized one.
     *
     * @throws WorkspaceAccessDeniedException otherwise
     */
    public void requireSameWorkspace(UUID requestedWorkspaceId) {
        if (!workspaceId.equals(requestedWorkspaceId)) {
            throw new WorkspaceAccessDeniedException(requestedWorkspaceId, WorkspaceAccessDeniedException.Reason.NO_MEMBERSHIP);
        }
    }

    public UUID userId() {
        return userId;
    }

    public UUID workspaceId() {
        return workspaceId;
    }

    public String workspaceName() {
        return workspaceName;
    }

    public WorkspaceRole role() {
        return role;
    }

    public Set<WorkspacePermission> permissions() {
        return permissions;
    }

    @Override
    public String toString() {
        return "WorkspaceAccess[userId=" + userId + ", workspaceId=" + workspaceId + ", role=" + role + "]";
    }
}

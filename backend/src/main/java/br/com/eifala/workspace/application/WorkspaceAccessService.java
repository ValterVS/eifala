package br.com.eifala.workspace.application;

import br.com.eifala.shared.application.PageQuery;
import br.com.eifala.workspace.application.WorkspaceAccessDeniedException.Reason;
import br.com.eifala.workspace.application.port.AccessibleWorkspace;
import br.com.eifala.workspace.application.port.WorkspaceMembershipRepository;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.Workspace;
import br.com.eifala.workspace.domain.WorkspaceMembership;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Single place where workspace authorization is decided, always from the current database state:
 * the workspace must exist and be active, and the user must hold an active membership in it. There is
 * no global role that bypasses these checks.
 *
 * <p>The user's own status (active or not) is checked by the identity module before calling this
 * service. The user id must come from the authenticated session, never from client input.
 */
@Service
@Transactional(readOnly = true)
public class WorkspaceAccessService {

    private final WorkspaceRepository workspaces;
    private final WorkspaceMembershipRepository memberships;

    public WorkspaceAccessService(WorkspaceRepository workspaces, WorkspaceMembershipRepository memberships) {
        this.workspaces = workspaces;
        this.memberships = memberships;
    }

    /** @throws WorkspaceAccessDeniedException when the user may not act on the workspace now */
    public WorkspaceAccess authorize(UUID userId, UUID workspaceId) {
        WorkspaceMembership membership = memberships.findByWorkspaceIdAndUserId(workspaceId, userId)
                .orElseThrow(() -> new WorkspaceAccessDeniedException(workspaceId, Reason.NO_MEMBERSHIP));
        Workspace workspace = workspaces.findById(workspaceId)
                .orElseThrow(() -> new WorkspaceAccessDeniedException(workspaceId, Reason.NO_MEMBERSHIP));
        if (!workspace.isActive()) {
            throw new WorkspaceAccessDeniedException(workspaceId, Reason.WORKSPACE_INACTIVE);
        }
        if (!membership.isActive()) {
            throw new WorkspaceAccessDeniedException(workspaceId, Reason.MEMBERSHIP_INACTIVE);
        }
        return new WorkspaceAccess(userId, workspaceId, workspace.name(), membership.role(),
                membership.permissions());
    }

    /** Active workspaces where the user has an active membership, at most {@link PageQuery#MAX_SIZE}. */
    public List<AccessibleWorkspace> accessibleWorkspaces(UUID userId) {
        return memberships.findAccessibleByUserId(userId, PageQuery.first(PageQuery.MAX_SIZE));
    }
}

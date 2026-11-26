package br.com.eifala.identity.application;

import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.identity.domain.SecurityEventReason;
import br.com.eifala.workspace.application.WorkspaceAccess;
import br.com.eifala.workspace.application.WorkspaceAccessDeniedException;
import br.com.eifala.workspace.application.WorkspaceAccessService;
import br.com.eifala.workspace.application.port.AccessibleWorkspace;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Selection and re-authorization of the workspace a session works on. A workspace id received from the
 * client is only a request: access is granted after checking, in this order, the user, the workspace
 * and the membership, all from the database. Every decision is audited.
 */
@Service
public class WorkspaceSelection {

    private final UserRepository users;
    private final WorkspaceAccessService accessService;
    private final SecurityAudit audit;

    public WorkspaceSelection(UserRepository users, WorkspaceAccessService accessService, SecurityAudit audit) {
        this.users = users;
        this.accessService = accessService;
        this.audit = audit;
    }

    /** Workspaces the user may select now; empty for inactive users. */
    public List<AccessibleWorkspace> accessibleWorkspaces(UUID userId) {
        return isActiveUser(userId) ? accessService.accessibleWorkspaces(userId) : List.of();
    }

    /**
     * Authorizes the selection of a workspace by an explicit user request.
     *
     * @throws WorkspaceAccessDeniedException when not allowed (audited)
     */
    public WorkspaceAccess select(UUID userId, UUID workspaceId) {
        WorkspaceAccess access = authorize(userId, workspaceId);
        audit.workspaceSelected(userId, workspaceId);
        return access;
    }

    /**
     * Selects the only accessible workspace, if there is exactly one, through the same checks as
     * {@link #select}. Used right after login.
     */
    public Optional<WorkspaceAccess> selectSingleAccessible(UUID userId) {
        List<AccessibleWorkspace> accessible = accessibleWorkspaces(userId);
        if (accessible.size() != 1) {
            return Optional.empty();
        }
        return Optional.of(select(userId, accessible.getFirst().workspaceId()));
    }

    /**
     * Re-authorizes a previously selected workspace for the current request. Revoked memberships,
     * changed roles and deactivated workspaces take effect immediately.
     *
     * @throws WorkspaceAccessDeniedException when access is no longer allowed (audited)
     */
    public WorkspaceAccess reauthorize(UUID userId, UUID workspaceId) {
        return authorize(userId, workspaceId);
    }

    private WorkspaceAccess authorize(UUID userId, UUID workspaceId) {
        if (!isActiveUser(userId)) {
            // The session filter normally ends such sessions first; this keeps the rule local and explicit.
            audit.workspaceAccessDenied(userId, workspaceId, SecurityEventReason.USER_INACTIVE);
            throw new WorkspaceAccessDeniedException(workspaceId, WorkspaceAccessDeniedException.Reason.NO_MEMBERSHIP);
        }
        try {
            return accessService.authorize(userId, workspaceId);
        } catch (WorkspaceAccessDeniedException denied) {
            audit.workspaceAccessDenied(userId, workspaceId, auditReason(denied.reason()));
            throw denied;
        }
    }

    private boolean isActiveUser(UUID userId) {
        return users.findById(userId).filter(user -> user.isActive()).isPresent();
    }

    private static SecurityEventReason auditReason(WorkspaceAccessDeniedException.Reason reason) {
        return switch (reason) {
            case NO_MEMBERSHIP -> SecurityEventReason.NO_MEMBERSHIP;
            case MEMBERSHIP_INACTIVE -> SecurityEventReason.MEMBERSHIP_INACTIVE;
            case WORKSPACE_INACTIVE -> SecurityEventReason.WORKSPACE_INACTIVE;
        };
    }
}

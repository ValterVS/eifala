package br.com.eifala.workspace.application;

import java.util.UUID;

/**
 * The user may not act on the requested workspace. The reason is for the audit trail only: clients
 * always receive the same response, whether the workspace exists or not.
 */
public class WorkspaceAccessDeniedException extends RuntimeException {

    public enum Reason {
        /** No membership for this user, or no such workspace. */
        NO_MEMBERSHIP,
        MEMBERSHIP_INACTIVE,
        WORKSPACE_INACTIVE
    }

    private final UUID workspaceId;
    private final Reason reason;

    public WorkspaceAccessDeniedException(UUID workspaceId, Reason reason) {
        super("Access to workspace denied: " + reason);
        this.workspaceId = workspaceId;
        this.reason = reason;
    }

    public UUID workspaceId() {
        return workspaceId;
    }

    public Reason reason() {
        return reason;
    }
}

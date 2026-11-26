package br.com.eifala.workspace.application;

import br.com.eifala.workspace.domain.WorkspacePermission;

/** The user's current role in the workspace does not grant the permission an operation requires. */
public class WorkspacePermissionDeniedException extends RuntimeException {

    public WorkspacePermissionDeniedException(WorkspacePermission permission) {
        super("Missing workspace permission " + permission);
    }
}

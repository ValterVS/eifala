package br.com.eifala.workspace.domain;

/**
 * Permission checked by application operations inside a workspace. Only permissions required by
 * operations that actually exist are declared; the preliminary matrix for future permissions lives
 * in docs/security.md and is added here together with the operation that needs it.
 */
public enum WorkspacePermission {

    /** Read the identification data of the workspace (GET /api/v1/workspaces/current). */
    WORKSPACE_VIEW
}

package br.com.eifala.workspace.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Role of a user inside one workspace. A role never grants access to any other workspace.
 *
 * <p>Permissions are listed explicitly per role: there is no implicit hierarchy derived from
 * declaration order, ordinals or name comparisons. Adding a permission means deciding, role by role,
 * whether it is granted.
 */
public enum WorkspaceRole {
    OWNER,
    ADMIN,
    AGENT;

    /** Permissions granted by this role while the membership and the workspace are active. */
    public Set<WorkspacePermission> permissions() {
        return switch (this) {
            case OWNER -> EnumSet.of(WorkspacePermission.WORKSPACE_VIEW);
            case ADMIN -> EnumSet.of(WorkspacePermission.WORKSPACE_VIEW);
            case AGENT -> EnumSet.of(WorkspacePermission.WORKSPACE_VIEW);
        };
    }

    public boolean grants(WorkspacePermission permission) {
        return permissions().contains(permission);
    }
}

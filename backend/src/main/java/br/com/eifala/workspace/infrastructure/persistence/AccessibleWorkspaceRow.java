package br.com.eifala.workspace.infrastructure.persistence;

import br.com.eifala.workspace.domain.WorkspaceRole;
import java.util.UUID;

/** Query projection for accessible workspaces. Internal to this module. */
record AccessibleWorkspaceRow(UUID workspaceId, String name, WorkspaceRole role) {
}

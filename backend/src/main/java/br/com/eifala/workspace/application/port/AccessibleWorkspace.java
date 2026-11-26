package br.com.eifala.workspace.application.port;

import br.com.eifala.workspace.domain.WorkspaceRole;
import java.util.UUID;

/**
 * A workspace a user can currently access: the workspace is active and the user's membership in it
 * is active. Read model only; selecting it still requires a fresh authorization check.
 */
public record AccessibleWorkspace(UUID workspaceId, String name, WorkspaceRole role) {
}

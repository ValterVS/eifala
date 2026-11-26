package br.com.eifala.identity.presentation;

import br.com.eifala.workspace.application.port.AccessibleWorkspace;
import br.com.eifala.workspace.domain.WorkspaceRole;
import java.util.UUID;

/** A workspace the user may select, with their role in it. */
record AccessibleWorkspaceResponse(UUID id, String name, WorkspaceRole role) {

    static AccessibleWorkspaceResponse from(AccessibleWorkspace workspace) {
        return new AccessibleWorkspaceResponse(workspace.workspaceId(), workspace.name(), workspace.role());
    }
}

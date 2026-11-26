package br.com.eifala.identity.presentation;

import br.com.eifala.workspace.application.WorkspaceAccess;
import br.com.eifala.workspace.domain.WorkspacePermission;
import br.com.eifala.workspace.domain.WorkspaceRole;
import java.util.List;
import java.util.UUID;

/** The workspace the session is authorized for, with the user's current role and permissions there. */
record SelectedWorkspaceResponse(UUID id, String name, WorkspaceRole role, List<WorkspacePermission> permissions) {

    static SelectedWorkspaceResponse from(WorkspaceAccess access) {
        return new SelectedWorkspaceResponse(access.workspaceId(), access.workspaceName(), access.role(),
                access.permissions().stream().sorted().toList());
    }
}

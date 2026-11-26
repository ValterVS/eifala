package br.com.eifala.workspace.application;

import br.com.eifala.shared.application.AggregateNotFoundException;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.Workspace;
import br.com.eifala.workspace.domain.WorkspacePermission;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use case: read the data of the workspace the request is authorized for. */
@Service
@Transactional(readOnly = true)
public class CurrentWorkspaceQuery {

    private final WorkspaceRepository workspaces;

    public CurrentWorkspaceQuery(WorkspaceRepository workspaces) {
        this.workspaces = workspaces;
    }

    public CurrentWorkspace describe(WorkspaceAccess access) {
        access.require(WorkspacePermission.WORKSPACE_VIEW);
        Workspace workspace = workspaces.findById(access.workspaceId())
                .orElseThrow(() -> new AggregateNotFoundException("Workspace", access.workspaceId()));
        return new CurrentWorkspace(workspace.id(), workspace.name(), workspace.createdAt(), access.role(),
                access.permissions());
    }
}

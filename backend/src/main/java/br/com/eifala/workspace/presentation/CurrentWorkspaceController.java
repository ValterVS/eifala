package br.com.eifala.workspace.presentation;

import br.com.eifala.workspace.application.CurrentWorkspace;
import br.com.eifala.workspace.application.CurrentWorkspaceQuery;
import br.com.eifala.workspace.application.WorkspaceAccess;
import br.com.eifala.workspace.domain.WorkspacePermission;
import br.com.eifala.workspace.domain.WorkspaceRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Workspace-scoped API. {@link WorkspaceAccess} is resolved by the security layer from the authenticated
 * user's current membership: for {@code /{workspaceId}} the workspace named in the path is authorized
 * explicitly; for {@code /current}, the one selected in the session. This controller never authorizes
 * anything itself.
 */
@RestController
@RequestMapping("/api/v1/workspaces")
@Tag(name = "Workspaces", description = "Data of the authorized workspace")
class CurrentWorkspaceController {

    private final CurrentWorkspaceQuery currentWorkspace;

    CurrentWorkspaceController(CurrentWorkspaceQuery currentWorkspace) {
        this.currentWorkspace = currentWorkspace;
    }

    @GetMapping("/current")
    @Operation(summary = "Data of the selected workspace, with the user's current role and permissions")
    CurrentWorkspaceResponse current(WorkspaceAccess access) {
        return CurrentWorkspaceResponse.from(currentWorkspace.describe(access));
    }

    /**
     * Data of a workspace named explicitly, with the user's role and permissions there. The web pages use
     * this form, so each browser tab keeps working on the workspace in its own URL.
     */
    @GetMapping("/{workspaceId}")
    @Operation(summary = "Data of a workspace the user is a member of, with their current role and permissions")
    CurrentWorkspaceResponse byId(@PathVariable UUID workspaceId, WorkspaceAccess access) {
        access.requireSameWorkspace(workspaceId);
        return CurrentWorkspaceResponse.from(currentWorkspace.describe(access));
    }

    record CurrentWorkspaceResponse(UUID id, String name, Instant createdAt, WorkspaceRole role,
            List<WorkspacePermission> permissions) {

        static CurrentWorkspaceResponse from(CurrentWorkspace workspace) {
            return new CurrentWorkspaceResponse(workspace.id(), workspace.name(), workspace.createdAt(),
                    workspace.role(), workspace.permissions().stream().sorted().toList());
        }
    }
}

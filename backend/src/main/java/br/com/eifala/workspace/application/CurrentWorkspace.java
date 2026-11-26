package br.com.eifala.workspace.application;

import br.com.eifala.workspace.domain.WorkspacePermission;
import br.com.eifala.workspace.domain.WorkspaceRole;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Identification data of the authorized workspace, as seen by the current user. */
public record CurrentWorkspace(UUID id, String name, Instant createdAt, WorkspaceRole role,
        Set<WorkspacePermission> permissions) {
}

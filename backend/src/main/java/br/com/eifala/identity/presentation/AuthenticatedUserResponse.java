package br.com.eifala.identity.presentation;

import br.com.eifala.identity.application.UserProfile;
import br.com.eifala.workspace.application.WorkspaceAccess;
import java.util.Optional;
import java.util.UUID;

/**
 * Minimal identity of the authenticated user and, when one is selected and still authorized, the
 * current workspace. No credentials, session data or internal settings.
 */
record AuthenticatedUserResponse(UUID id, String displayName, String email, SelectedWorkspaceResponse currentWorkspace) {

    static AuthenticatedUserResponse from(UserProfile profile, Optional<WorkspaceAccess> workspace) {
        return new AuthenticatedUserResponse(profile.id(), profile.displayName(), profile.email(),
                workspace.map(SelectedWorkspaceResponse::from).orElse(null));
    }
}

package br.com.eifala.identity.presentation;

import br.com.eifala.identity.application.UserProfile;
import java.util.UUID;

/** Minimal identity of the authenticated user: no credentials, session data or internal settings. */
record AuthenticatedUserResponse(UUID id, String displayName, String email) {

    static AuthenticatedUserResponse from(UserProfile profile) {
        return new AuthenticatedUserResponse(profile.id(), profile.displayName(), profile.email());
    }
}

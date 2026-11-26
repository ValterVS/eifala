package br.com.eifala.identity.presentation;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Request to work on a workspace. Only a request: the server authorizes it against the membership. */
record SelectWorkspaceRequest(@NotNull UUID workspaceId) {
}

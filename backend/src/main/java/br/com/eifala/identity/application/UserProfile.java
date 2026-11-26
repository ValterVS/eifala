package br.com.eifala.identity.application;

import java.util.UUID;

/** Public data of the authenticated user. Never carries credentials or status internals. */
public record UserProfile(UUID id, String displayName, String email) {
}

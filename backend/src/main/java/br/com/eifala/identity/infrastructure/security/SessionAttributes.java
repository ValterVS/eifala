package br.com.eifala.identity.infrastructure.security;

/**
 * Names of the application attributes kept in the server-side session, besides Spring Security's own
 * security context. Values are plain {@link Long} and {@link String} so that session deserialization
 * can stay restricted to a small allow-list.
 */
final class SessionAttributes {

    /** Epoch milliseconds of the login that created the session; drives the absolute session timeout. */
    static final String AUTHENTICATED_AT = "eifala.authenticatedAt";

    /**
     * Workspace the user selected, as a UUID string. A selection request only: it is re-authorized
     * against the current membership on every use and never grants access by itself.
     */
    static final String SELECTED_WORKSPACE = "eifala.selectedWorkspaceId";

    private SessionAttributes() {
    }
}

package br.com.eifala.identity.infrastructure.security;

import java.io.Serial;
import java.io.Serializable;
import java.util.UUID;
import org.springframework.security.core.AuthenticatedPrincipal;

/**
 * Principal stored in the server-side session after login. Holds only the user id: no e-mail, name,
 * role or workspace, so the session never becomes a stale source of authorization. Everything else is
 * read from the database on each request. {@link #getName()} is the user id, which Spring Session
 * stores as the session's principal name.
 */
public record SessionUser(UUID userId) implements AuthenticatedPrincipal, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public SessionUser {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required");
        }
    }

    @Override
    public String getName() {
        return userId.toString();
    }
}

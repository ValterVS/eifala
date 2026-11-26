package br.com.eifala.identity.application.port;

import br.com.eifala.identity.domain.PasswordCredential;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence contract for password credentials. Only the authentication infrastructure reads them;
 * they are never exposed to presentation code.
 */
public interface CredentialRepository {

    /**
     * Stores the credential of a user that has none. Never overwrites: a second credential for the
     * same user raises {@link org.springframework.dao.DataIntegrityViolationException}.
     */
    void create(PasswordCredential credential);

    Optional<PasswordCredential> findByUserId(UUID userId);
}

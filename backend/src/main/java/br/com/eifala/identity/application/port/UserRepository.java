package br.com.eifala.identity.application.port;

import br.com.eifala.identity.domain.EmailAddress;
import br.com.eifala.identity.domain.User;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence contract for global user identities. Users are not owned by a workspace, so lookups
 * are by id or by normalized e-mail; there is intentionally no listing operation.
 */
public interface UserRepository {

    /**
     * Stores a new user. Never overwrites: an existing id or e-mail raises
     * {@link org.springframework.dao.DataIntegrityViolationException}, also under concurrent creation.
     */
    void create(User user);

    Optional<User> findById(UUID id);

    /** Finds by the normalized address; {@link EmailAddress} guarantees the same normalization as storage. */
    Optional<User> findByEmail(EmailAddress email);

    /**
     * Stores the current display name, status and updatedAt of an existing user.
     *
     * @throws br.com.eifala.shared.application.AggregateNotFoundException if it does not exist
     */
    void update(User user);
}

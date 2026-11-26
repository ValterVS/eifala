package br.com.eifala.identity.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Spring Data access for credentials. Marker {@link Repository}: no generic operations are inherited. */
interface UserCredentialJpaRepository extends Repository<UserCredentialJpaEntity, UUID> {

    Optional<UserCredentialJpaEntity> findByUserId(UUID userId);
}

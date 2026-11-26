package br.com.eifala.identity.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Spring Data access for users. Marker {@link Repository}: no findAll, save or delete are inherited. */
interface UserJpaRepository extends Repository<UserJpaEntity, UUID> {

    Optional<UserJpaEntity> findById(UUID id);

    Optional<UserJpaEntity> findByEmail(String email);
}

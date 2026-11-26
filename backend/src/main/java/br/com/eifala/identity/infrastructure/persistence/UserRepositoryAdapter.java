package br.com.eifala.identity.infrastructure.persistence;

import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.identity.domain.EmailAddress;
import br.com.eifala.identity.domain.User;
import br.com.eifala.shared.application.AggregateNotFoundException;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** JPA implementation of {@link UserRepository}. Writes are flushed so constraint violations surface here. */
@Repository
@Transactional
class UserRepositoryAdapter implements UserRepository {

    private final UserJpaRepository jpaRepository;
    private final EntityManager entityManager;

    UserRepositoryAdapter(UserJpaRepository jpaRepository, EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
    }

    @Override
    public void create(User user) {
        // persist (never merge): an existing id fails; uq_users_email rejects a duplicate e-mail.
        entityManager.persist(UserMapper.toEntity(user));
        entityManager.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findById(UUID id) {
        return jpaRepository.findById(id).map(UserMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<User> findByEmail(EmailAddress email) {
        return jpaRepository.findByEmail(email.value()).map(UserMapper::toDomain);
    }

    @Override
    public void update(User user) {
        UserJpaEntity entity = jpaRepository.findById(user.id())
                .orElseThrow(() -> new AggregateNotFoundException("User", user.id()));
        UserMapper.copyMutableState(user, entity);
        entityManager.flush();
    }
}

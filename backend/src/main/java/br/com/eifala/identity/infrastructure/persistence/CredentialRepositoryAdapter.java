package br.com.eifala.identity.infrastructure.persistence;

import br.com.eifala.identity.application.port.CredentialRepository;
import br.com.eifala.identity.domain.PasswordCredential;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** JPA implementation of {@link CredentialRepository}. */
@Repository
@Transactional
class CredentialRepositoryAdapter implements CredentialRepository {

    private final UserCredentialJpaRepository jpaRepository;
    private final EntityManager entityManager;

    CredentialRepositoryAdapter(UserCredentialJpaRepository jpaRepository, EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
    }

    @Override
    public void create(PasswordCredential credential) {
        entityManager.persist(UserMapper.toEntity(credential));
        entityManager.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PasswordCredential> findByUserId(UUID userId) {
        return jpaRepository.findByUserId(userId).map(UserMapper::toDomain);
    }
}

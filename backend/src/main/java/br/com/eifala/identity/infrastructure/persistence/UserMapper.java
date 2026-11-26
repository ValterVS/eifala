package br.com.eifala.identity.infrastructure.persistence;

import static br.com.eifala.shared.infrastructure.persistence.PersistenceInstants.toStoredPrecision;

import br.com.eifala.identity.domain.EmailAddress;
import br.com.eifala.identity.domain.PasswordCredential;
import br.com.eifala.identity.domain.User;

/** Explicit conversion between identity domain objects and their persistence representations. */
final class UserMapper {

    private UserMapper() {
    }

    static UserJpaEntity toEntity(User user) {
        return new UserJpaEntity(user.id(), user.email().value(), user.displayName(), user.status(),
                toStoredPrecision(user.createdAt()), toStoredPrecision(user.updatedAt()));
    }

    /** Reconstitutes through {@link User#restore}, so stored data is validated by the domain. */
    static User toDomain(UserJpaEntity entity) {
        return User.restore(entity.getId(), EmailAddress.of(entity.getEmail()), entity.getDisplayName(),
                entity.getStatus(), entity.getCreatedAt(), entity.getUpdatedAt());
    }

    static void copyMutableState(User user, UserJpaEntity entity) {
        entity.updateState(user.displayName(), user.status(), toStoredPrecision(user.updatedAt()));
    }

    static UserCredentialJpaEntity toEntity(PasswordCredential credential) {
        return new UserCredentialJpaEntity(credential.userId(), credential.passwordHash(),
                toStoredPrecision(credential.createdAt()), toStoredPrecision(credential.updatedAt()));
    }

    static PasswordCredential toDomain(UserCredentialJpaEntity entity) {
        return new PasswordCredential(entity.getUserId(), entity.getPasswordHash(), entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}

package br.com.eifala.identity.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Persistence representation of {@link br.com.eifala.identity.domain.PasswordCredential}. Internal. */
@Entity
@Table(name = "user_credentials")
class UserCredentialJpaEntity {

    @Id
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserCredentialJpaEntity() {
    }

    UserCredentialJpaEntity(UUID userId, String passwordHash, Instant createdAt, Instant updatedAt) {
        this.userId = userId;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    UUID getUserId() {
        return userId;
    }

    String getPasswordHash() {
        return passwordHash;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }

    @Override
    public String toString() {
        return "UserCredentialJpaEntity[userId=" + userId + ", passwordHash=redacted]";
    }
}

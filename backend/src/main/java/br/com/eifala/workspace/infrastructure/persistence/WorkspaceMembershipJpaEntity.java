package br.com.eifala.workspace.infrastructure.persistence;

import br.com.eifala.workspace.domain.MembershipStatus;
import br.com.eifala.workspace.domain.WorkspaceRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/** Persistence representation of {@link br.com.eifala.workspace.domain.WorkspaceMembership}. Internal. */
@Entity
@Table(name = "workspace_memberships")
@IdClass(WorkspaceMembershipJpaEntity.Key.class)
class WorkspaceMembershipJpaEntity {

    @Id
    @Column(name = "workspace_id", nullable = false, updatable = false)
    private UUID workspaceId;

    @Id
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 16)
    private WorkspaceRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private MembershipStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WorkspaceMembershipJpaEntity() {
    }

    WorkspaceMembershipJpaEntity(UUID workspaceId, UUID userId, WorkspaceRole role, MembershipStatus status,
            Instant createdAt, Instant updatedAt) {
        this.workspaceId = workspaceId;
        this.userId = userId;
        this.role = role;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    void updateState(WorkspaceRole role, MembershipStatus status, Instant updatedAt) {
        this.role = role;
        this.status = status;
        this.updatedAt = updatedAt;
    }

    UUID getWorkspaceId() {
        return workspaceId;
    }

    UUID getUserId() {
        return userId;
    }

    WorkspaceRole getRole() {
        return role;
    }

    MembershipStatus getStatus() {
        return status;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }

    /** Composite identifier (workspace_id, user_id). */
    record Key(UUID workspaceId, UUID userId) implements Serializable {

        @SuppressWarnings("unused") // required by JPA
        Key() {
            this(null, null);
        }
    }
}

package br.com.eifala.conversation.infrastructure.persistence;

import br.com.eifala.conversation.domain.ConversationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/**
 * Persistence representation of {@link br.com.eifala.conversation.domain.Conversation}. Internal
 * to this module. Contact and channel are scalar ids (separate aggregates, no JPA associations).
 */
@Entity
@Table(name = "conversations")
class ConversationJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "workspace_id", nullable = false, updatable = false)
    private UUID workspaceId;

    @Column(name = "contact_id", nullable = false, updatable = false)
    private UUID contactId;

    @Column(name = "channel_id", nullable = false, updatable = false)
    private UUID channelId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ConversationStatus status;

    @Column(name = "assigned_agent_id")
    private UUID assignedAgentId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected ConversationJpaEntity() {
    }

    ConversationJpaEntity(UUID id, UUID workspaceId, UUID contactId, UUID channelId, ConversationStatus status,
            UUID assignedAgentId, Instant createdAt, Instant updatedAt, Instant closedAt) {
        this.id = id;
        this.workspaceId = workspaceId;
        this.contactId = contactId;
        this.channelId = channelId;
        this.status = status;
        this.assignedAgentId = assignedAgentId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.closedAt = closedAt;
    }

    void updateState(ConversationStatus status, UUID assignedAgentId, Instant updatedAt, Instant closedAt) {
        this.status = status;
        this.assignedAgentId = assignedAgentId;
        this.updatedAt = updatedAt;
        this.closedAt = closedAt;
    }

    UUID getId() {
        return id;
    }

    UUID getWorkspaceId() {
        return workspaceId;
    }

    UUID getContactId() {
        return contactId;
    }

    UUID getChannelId() {
        return channelId;
    }

    ConversationStatus getStatus() {
        return status;
    }

    UUID getAssignedAgentId() {
        return assignedAgentId;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }

    Instant getClosedAt() {
        return closedAt;
    }

    /** Managed by Hibernate; {@code null} only before the entity is first persisted. */
    Long getVersion() {
        return version;
    }
}

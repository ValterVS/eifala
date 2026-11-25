package br.com.eifala.messaging.infrastructure.persistence;

import br.com.eifala.messaging.domain.MessageAuthorType;
import br.com.eifala.messaging.domain.MessageDirection;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Persistence representation of {@link br.com.eifala.messaging.domain.Message}. Internal to this
 * module. {@link Immutable}: Hibernate never issues UPDATE statements for it. The generated column
 * {@code contact_author_id} exists only for database integrity and is intentionally not mapped.
 */
@Entity
@Immutable
@Table(name = "messages")
class MessageJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "workspace_id", nullable = false, updatable = false)
    private UUID workspaceId;

    @Column(name = "conversation_id", nullable = false, updatable = false)
    private UUID conversationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, updatable = false, length = 16)
    private MessageDirection direction;

    @Enumerated(EnumType.STRING)
    @Column(name = "author_type", nullable = false, updatable = false, length = 16)
    private MessageAuthorType authorType;

    @Column(name = "author_id", updatable = false)
    private UUID authorId;

    @Column(name = "content", nullable = false, updatable = false)
    private String content;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    protected MessageJpaEntity() {
    }

    MessageJpaEntity(UUID id, UUID workspaceId, UUID conversationId, MessageDirection direction,
            MessageAuthorType authorType, UUID authorId, String content, Instant occurredAt, Instant recordedAt) {
        this.id = id;
        this.workspaceId = workspaceId;
        this.conversationId = conversationId;
        this.direction = direction;
        this.authorType = authorType;
        this.authorId = authorId;
        this.content = content;
        this.occurredAt = occurredAt;
        this.recordedAt = recordedAt;
    }

    UUID getId() {
        return id;
    }

    UUID getWorkspaceId() {
        return workspaceId;
    }

    UUID getConversationId() {
        return conversationId;
    }

    MessageDirection getDirection() {
        return direction;
    }

    MessageAuthorType getAuthorType() {
        return authorType;
    }

    UUID getAuthorId() {
        return authorId;
    }

    String getContent() {
        return content;
    }

    Instant getOccurredAt() {
        return occurredAt;
    }

    Instant getRecordedAt() {
        return recordedAt;
    }
}

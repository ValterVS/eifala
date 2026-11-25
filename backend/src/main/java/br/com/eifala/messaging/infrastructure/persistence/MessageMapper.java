package br.com.eifala.messaging.infrastructure.persistence;

import static br.com.eifala.shared.infrastructure.persistence.PersistenceInstants.toStoredPrecision;

import br.com.eifala.messaging.domain.Message;

/** Explicit conversion between the message domain model and its persistence representation. */
final class MessageMapper {

    private MessageMapper() {
    }

    /** Content is copied verbatim: no trimming or normalization. */
    static MessageJpaEntity toEntity(Message message) {
        return new MessageJpaEntity(message.id(), message.workspaceId(), message.conversationId(), message.direction(),
                message.authorType(), message.authorId().orElse(null), message.content(),
                toStoredPrecision(message.occurredAt()), toStoredPrecision(message.recordedAt()));
    }

    /**
     * Reconstitutes through {@link Message#restore}, which validates the message's own invariants
     * but deliberately not the conversation's current state: historical messages stay readable
     * after the conversation changes status or closes.
     */
    static Message toDomain(MessageJpaEntity entity) {
        return Message.restore(entity.getId(), entity.getWorkspaceId(), entity.getConversationId(),
                entity.getDirection(), entity.getAuthorType(), entity.getAuthorId(), entity.getContent(),
                entity.getOccurredAt(), entity.getRecordedAt());
    }
}

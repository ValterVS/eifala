package br.com.eifala.conversation.infrastructure.persistence;

import static br.com.eifala.shared.infrastructure.persistence.PersistenceInstants.toStoredPrecision;

import br.com.eifala.conversation.application.port.VersionedConversation;
import br.com.eifala.conversation.domain.Conversation;

/**
 * Explicit conversion between the conversation domain model and its persistence representation.
 * The version is never set from the domain side: Hibernate owns it.
 */
final class ConversationMapper {

    private ConversationMapper() {
    }

    static ConversationJpaEntity toEntity(Conversation conversation) {
        return new ConversationJpaEntity(conversation.id(), conversation.workspaceId(), conversation.contactId(),
                conversation.channelId(), conversation.status(), conversation.assignedAgentId().orElse(null),
                toStoredPrecision(conversation.createdAt()), toStoredPrecision(conversation.updatedAt()),
                toStoredPrecision(conversation.closedAt().orElse(null)));
    }

    /** Reconstitutes through {@link Conversation#restore}, so stored data is validated by the domain. */
    static Conversation toDomain(ConversationJpaEntity entity) {
        return Conversation.restore(entity.getId(), entity.getWorkspaceId(), entity.getContactId(),
                entity.getChannelId(), entity.getStatus(), entity.getAssignedAgentId(), entity.getCreatedAt(),
                entity.getUpdatedAt(), entity.getClosedAt());
    }

    static VersionedConversation toVersioned(ConversationJpaEntity entity) {
        return new VersionedConversation(toDomain(entity), entity.getVersion());
    }

    static void copyMutableState(Conversation conversation, ConversationJpaEntity entity) {
        entity.updateState(conversation.status(), conversation.assignedAgentId().orElse(null),
                toStoredPrecision(conversation.updatedAt()), toStoredPrecision(conversation.closedAt().orElse(null)));
    }
}

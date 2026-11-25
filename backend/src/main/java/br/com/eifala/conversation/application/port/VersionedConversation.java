package br.com.eifala.conversation.application.port;

import br.com.eifala.conversation.domain.Conversation;
import java.util.Objects;

/**
 * A conversation together with the persisted version it was read at. The version is an
 * optimistic-concurrency token owned by persistence, kept outside the domain model. Pass it back
 * to {@link ConversationRepository#update} so that updates based on stale reads are rejected.
 */
public record VersionedConversation(Conversation conversation, long version) {

    public VersionedConversation {
        Objects.requireNonNull(conversation, "conversation");
        if (version < 0) {
            throw new IllegalArgumentException("version must not be negative");
        }
    }
}

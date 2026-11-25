package br.com.eifala.conversation.application.port;

import br.com.eifala.conversation.domain.Conversation;
import br.com.eifala.conversation.domain.ConversationStatus;
import br.com.eifala.shared.application.PageQuery;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence contract for conversations, with optimistic concurrency control. Every read is
 * scoped by workspace. Workspace scoping is data integrity, not authorization.
 */
public interface ConversationRepository {

    /**
     * Stores a new conversation. Never overwrites: an existing id raises
     * {@link org.springframework.dao.DataIntegrityViolationException}, as does a contact or channel
     * from another workspace.
     *
     * @return the initial version
     */
    long create(Conversation conversation);

    Optional<VersionedConversation> findByWorkspaceIdAndId(UUID workspaceId, UUID id);

    /** Conversations of a workspace ordered by creation time, then id. */
    List<VersionedConversation> findByWorkspaceId(UUID workspaceId, PageQuery page);

    /** Conversations of a workspace in the given status, ordered by creation time, then id. */
    List<VersionedConversation> findByWorkspaceIdAndStatus(UUID workspaceId, ConversationStatus status,
            PageQuery page);

    /**
     * Stores status, assigned agent, updatedAt and closedAt if, and only if, the stored version
     * still equals {@code expectedVersion} (the version the caller read). Identity, workspace,
     * contact and channel are never changed.
     *
     * @return the new version
     * @throws org.springframework.dao.OptimisticLockingFailureException if the conversation was
     *         changed since it was read
     * @throws br.com.eifala.shared.application.AggregateNotFoundException if no such conversation
     *         exists in that workspace
     */
    long update(Conversation conversation, long expectedVersion);
}

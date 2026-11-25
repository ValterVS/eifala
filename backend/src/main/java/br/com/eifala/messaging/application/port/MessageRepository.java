package br.com.eifala.messaging.application.port;

import br.com.eifala.messaging.domain.Message;
import br.com.eifala.shared.application.PageQuery;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence contract for messages. Messages are immutable: there is no update or delete.
 * Every read is scoped by workspace. Workspace scoping is data integrity, not authorization.
 */
public interface MessageRepository {

    /**
     * Records a new message. A message id that already exists is never overwritten: the call fails
     * with {@link org.springframework.dao.DataIntegrityViolationException} and the stored message is
     * unchanged. Provider-level idempotency (external message ids) is not handled here.
     */
    void record(Message message);

    Optional<Message> findByWorkspaceIdAndId(UUID workspaceId, UUID id);

    /**
     * Messages of a conversation in chronological order: by {@code occurredAt}, then by id
     * (PostgreSQL UUID byte order) as a deterministic tie-breaker.
     */
    List<Message> findByWorkspaceIdAndConversationId(UUID workspaceId, UUID conversationId, PageQuery page);
}

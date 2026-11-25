package br.com.eifala.messaging.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/** Spring Data access for messages. Read-only, workspace-scoped queries; nothing generic is inherited. */
interface MessageJpaRepository extends Repository<MessageJpaEntity, UUID> {

    Optional<MessageJpaEntity> findByWorkspaceIdAndId(UUID workspaceId, UUID id);

    List<MessageJpaEntity> findByWorkspaceIdAndConversationId(UUID workspaceId, UUID conversationId,
            Pageable pageable);
}

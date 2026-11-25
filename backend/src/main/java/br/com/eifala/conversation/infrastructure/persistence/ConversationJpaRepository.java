package br.com.eifala.conversation.infrastructure.persistence;

import br.com.eifala.conversation.domain.ConversationStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/** Spring Data access for conversations. Only workspace-scoped queries are declared; nothing generic is inherited. */
interface ConversationJpaRepository extends Repository<ConversationJpaEntity, UUID> {

    Optional<ConversationJpaEntity> findByWorkspaceIdAndId(UUID workspaceId, UUID id);

    List<ConversationJpaEntity> findByWorkspaceId(UUID workspaceId, Pageable pageable);

    List<ConversationJpaEntity> findByWorkspaceIdAndStatus(UUID workspaceId, ConversationStatus status,
            Pageable pageable);
}

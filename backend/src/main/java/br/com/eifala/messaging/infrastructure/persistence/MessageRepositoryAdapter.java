package br.com.eifala.messaging.infrastructure.persistence;

import br.com.eifala.messaging.application.port.MessageRepository;
import br.com.eifala.messaging.domain.Message;
import br.com.eifala.shared.application.PageQuery;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * JPA implementation of {@link MessageRepository}. Recording always inserts ({@code persist},
 * never {@code merge}), so an existing id fails with a primary-key violation instead of being
 * overwritten.
 */
@Repository
@Transactional
class MessageRepositoryAdapter implements MessageRepository {

    private static final Sort CHRONOLOGICAL_ORDER = Sort.by("occurredAt", "id");

    private final MessageJpaRepository jpaRepository;
    private final EntityManager entityManager;

    MessageRepositoryAdapter(MessageJpaRepository jpaRepository, EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
    }

    @Override
    public void record(Message message) {
        entityManager.persist(MessageMapper.toEntity(message));
        entityManager.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Message> findByWorkspaceIdAndId(UUID workspaceId, UUID id) {
        return jpaRepository.findByWorkspaceIdAndId(workspaceId, id).map(MessageMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Message> findByWorkspaceIdAndConversationId(UUID workspaceId, UUID conversationId, PageQuery page) {
        return jpaRepository.findByWorkspaceIdAndConversationId(workspaceId, conversationId,
                        PageRequest.of(page.page(), page.size(), CHRONOLOGICAL_ORDER))
                .stream()
                .map(MessageMapper::toDomain)
                .toList();
    }
}

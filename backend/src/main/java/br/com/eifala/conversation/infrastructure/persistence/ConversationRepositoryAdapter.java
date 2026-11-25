package br.com.eifala.conversation.infrastructure.persistence;

import br.com.eifala.conversation.application.port.ConversationRepository;
import br.com.eifala.conversation.application.port.VersionedConversation;
import br.com.eifala.conversation.domain.Conversation;
import br.com.eifala.conversation.domain.ConversationStatus;
import br.com.eifala.shared.application.AggregateNotFoundException;
import br.com.eifala.shared.application.PageQuery;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * JPA implementation of {@link ConversationRepository}.
 *
 * <p>Optimistic concurrency has two layers:
 * <ol>
 *   <li>{@link #update} compares the caller's {@code expectedVersion} (from its read) with the
 *       stored version, rejecting updates computed from stale state in another transaction.</li>
 *   <li>Hibernate's {@code @Version} then issues {@code UPDATE ... WHERE id = ? AND version = ?},
 *       rejecting a concurrent commit that happens between that check and the flush.</li>
 * </ol>
 * Both failures surface as {@link OptimisticLockingFailureException}.
 */
@Repository
@Transactional
class ConversationRepositoryAdapter implements ConversationRepository {

    private static final Sort CREATION_ORDER = Sort.by("createdAt", "id");

    private final ConversationJpaRepository jpaRepository;
    private final EntityManager entityManager;

    ConversationRepositoryAdapter(ConversationJpaRepository jpaRepository, EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
    }

    @Override
    public long create(Conversation conversation) {
        ConversationJpaEntity entity = ConversationMapper.toEntity(conversation);
        entityManager.persist(entity);
        entityManager.flush();
        return entity.getVersion();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VersionedConversation> findByWorkspaceIdAndId(UUID workspaceId, UUID id) {
        return jpaRepository.findByWorkspaceIdAndId(workspaceId, id).map(ConversationMapper::toVersioned);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VersionedConversation> findByWorkspaceId(UUID workspaceId, PageQuery page) {
        return jpaRepository.findByWorkspaceId(workspaceId, pageable(page)).stream()
                .map(ConversationMapper::toVersioned)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<VersionedConversation> findByWorkspaceIdAndStatus(UUID workspaceId, ConversationStatus status,
            PageQuery page) {
        return jpaRepository.findByWorkspaceIdAndStatus(workspaceId, status, pageable(page)).stream()
                .map(ConversationMapper::toVersioned)
                .toList();
    }

    @Override
    public long update(Conversation conversation, long expectedVersion) {
        ConversationJpaEntity entity = jpaRepository.findByWorkspaceIdAndId(conversation.workspaceId(), conversation.id())
                .orElseThrow(() -> new AggregateNotFoundException("Conversation", conversation.id()));
        if (entity.getVersion() != expectedVersion) {
            throw new OptimisticLockingFailureException("Conversation " + conversation.id()
                    + " was modified concurrently (expected version " + expectedVersion
                    + ", stored version " + entity.getVersion() + ")");
        }
        ConversationMapper.copyMutableState(conversation, entity);
        entityManager.flush();
        return entity.getVersion();
    }

    private static PageRequest pageable(PageQuery page) {
        return PageRequest.of(page.page(), page.size(), CREATION_ORDER);
    }
}

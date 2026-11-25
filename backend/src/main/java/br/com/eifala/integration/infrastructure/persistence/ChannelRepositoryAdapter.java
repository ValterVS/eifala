package br.com.eifala.integration.infrastructure.persistence;

import br.com.eifala.integration.application.port.ChannelRepository;
import br.com.eifala.integration.domain.Channel;
import br.com.eifala.shared.application.AggregateNotFoundException;
import br.com.eifala.shared.application.PageQuery;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** JPA implementation of {@link ChannelRepository}. Writes are flushed so constraint violations surface here. */
@Repository
@Transactional
class ChannelRepositoryAdapter implements ChannelRepository {

    private static final Sort CREATION_ORDER = Sort.by("createdAt", "id");

    private final ChannelJpaRepository jpaRepository;
    private final EntityManager entityManager;

    ChannelRepositoryAdapter(ChannelJpaRepository jpaRepository, EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
    }

    @Override
    public void create(Channel channel) {
        entityManager.persist(ChannelMapper.toEntity(channel));
        entityManager.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Channel> findByWorkspaceIdAndId(UUID workspaceId, UUID id) {
        return jpaRepository.findByWorkspaceIdAndId(workspaceId, id).map(ChannelMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Channel> findByWorkspaceId(UUID workspaceId, PageQuery page) {
        return jpaRepository.findByWorkspaceId(workspaceId, PageRequest.of(page.page(), page.size(), CREATION_ORDER))
                .stream()
                .map(ChannelMapper::toDomain)
                .toList();
    }

    @Override
    public void update(Channel channel) {
        ChannelJpaEntity entity = jpaRepository.findByWorkspaceIdAndId(channel.workspaceId(), channel.id())
                .orElseThrow(() -> new AggregateNotFoundException("Channel", channel.id()));
        ChannelMapper.copyMutableState(channel, entity);
        entityManager.flush();
    }
}

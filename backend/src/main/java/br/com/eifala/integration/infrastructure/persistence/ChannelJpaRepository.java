package br.com.eifala.integration.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/** Spring Data access for channels. Only workspace-scoped queries are declared; nothing generic is inherited. */
interface ChannelJpaRepository extends Repository<ChannelJpaEntity, UUID> {

    Optional<ChannelJpaEntity> findByWorkspaceIdAndId(UUID workspaceId, UUID id);

    List<ChannelJpaEntity> findByWorkspaceId(UUID workspaceId, Pageable pageable);
}

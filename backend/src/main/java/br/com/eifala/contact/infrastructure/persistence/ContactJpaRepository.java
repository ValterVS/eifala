package br.com.eifala.contact.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/** Spring Data access for contacts. Only workspace-scoped queries are declared; nothing generic is inherited. */
interface ContactJpaRepository extends Repository<ContactJpaEntity, UUID> {

    Optional<ContactJpaEntity> findByWorkspaceIdAndId(UUID workspaceId, UUID id);

    List<ContactJpaEntity> findByWorkspaceId(UUID workspaceId, Pageable pageable);
}

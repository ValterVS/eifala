package br.com.eifala.workspace.infrastructure.persistence;

import br.com.eifala.workspace.domain.MembershipStatus;
import br.com.eifala.workspace.domain.WorkspaceStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Spring Data access for memberships. Marker {@link Repository}: no generic operations are inherited. */
interface WorkspaceMembershipJpaRepository
        extends Repository<WorkspaceMembershipJpaEntity, WorkspaceMembershipJpaEntity.Key> {

    Optional<WorkspaceMembershipJpaEntity> findByWorkspaceIdAndUserId(UUID workspaceId, UUID userId);

    @Query("""
            select new br.com.eifala.workspace.infrastructure.persistence.AccessibleWorkspaceRow(w.id, w.name, m.role)
            from WorkspaceMembershipJpaEntity m, WorkspaceJpaEntity w
            where w.id = m.workspaceId
              and m.userId = :userId
              and m.status = :membershipStatus
              and w.status = :workspaceStatus
            order by w.name, w.id
            """)
    List<AccessibleWorkspaceRow> findAccessible(UUID userId, MembershipStatus membershipStatus,
            WorkspaceStatus workspaceStatus, Pageable pageable);
}

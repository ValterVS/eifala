package br.com.eifala.workspace.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.shared.application.PageQuery;
import br.com.eifala.workspace.application.WorkspaceAccessDeniedException.Reason;
import br.com.eifala.workspace.application.port.AccessibleWorkspace;
import br.com.eifala.workspace.application.port.WorkspaceMembershipRepository;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.Workspace;
import br.com.eifala.workspace.domain.WorkspaceMembership;
import br.com.eifala.workspace.domain.WorkspacePermission;
import br.com.eifala.workspace.domain.WorkspaceRole;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Authorization decisions of the application layer, without Spring or a database. */
class WorkspaceAccessServiceTest {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");
    private static final UUID USER = UUID.randomUUID();

    private final Map<UUID, Workspace> workspaces = new HashMap<>();
    private final Map<List<UUID>, WorkspaceMembership> memberships = new HashMap<>();
    private final WorkspaceAccessService service = new WorkspaceAccessService(new InMemoryWorkspaces(),
            new InMemoryMemberships());

    @Test
    void grantsAccessWithTheRoleAndPermissionsOfTheMembership() {
        Workspace workspace = workspace(true);
        member(workspace, WorkspaceRole.ADMIN, true);

        WorkspaceAccess access = service.authorize(USER, workspace.id());

        assertThat(access.userId()).isEqualTo(USER);
        assertThat(access.workspaceId()).isEqualTo(workspace.id());
        assertThat(access.role()).isEqualTo(WorkspaceRole.ADMIN);
        assertThat(access.permissions()).containsExactly(WorkspacePermission.WORKSPACE_VIEW);
    }

    @Test
    void deniesWithoutMembershipEvenIfTheWorkspaceExists() {
        Workspace workspace = workspace(true);

        assertDenied(workspace.id(), Reason.NO_MEMBERSHIP);
        assertDenied(UUID.randomUUID(), Reason.NO_MEMBERSHIP);
    }

    @Test
    void deniesInactiveMembershipAndInactiveWorkspace() {
        Workspace active = workspace(true);
        member(active, WorkspaceRole.OWNER, false);
        Workspace inactive = workspace(false);
        member(inactive, WorkspaceRole.OWNER, true);

        assertDenied(active.id(), Reason.MEMBERSHIP_INACTIVE);
        assertDenied(inactive.id(), Reason.WORKSPACE_INACTIVE);
    }

    @Test
    void anOwnerOfOneWorkspaceHasNoAccessToAnother() {
        Workspace mine = workspace(true);
        member(mine, WorkspaceRole.OWNER, true);
        Workspace someoneElses = workspace(true);

        assertThat(service.authorize(USER, mine.id()).role()).isEqualTo(WorkspaceRole.OWNER);
        assertDenied(someoneElses.id(), Reason.NO_MEMBERSHIP);
    }

    @Test
    void accessCannotBeReusedForAnotherWorkspaceId() {
        Workspace workspace = workspace(true);
        member(workspace, WorkspaceRole.AGENT, true);
        WorkspaceAccess access = service.authorize(USER, workspace.id());

        access.requireSameWorkspace(workspace.id());
        assertThatThrownBy(() -> access.requireSameWorkspace(UUID.randomUUID()))
                .isInstanceOf(WorkspaceAccessDeniedException.class);
    }

    @Test
    void missingPermissionIsRejected() {
        WorkspaceAccess access = new WorkspaceAccess(USER, UUID.randomUUID(), "Empresa", WorkspaceRole.AGENT,
                java.util.EnumSet.noneOf(WorkspacePermission.class));

        assertThat(access.has(WorkspacePermission.WORKSPACE_VIEW)).isFalse();
        assertThatThrownBy(() -> access.require(WorkspacePermission.WORKSPACE_VIEW))
                .isInstanceOf(WorkspacePermissionDeniedException.class);
        assertThatThrownBy(() -> access.permissions().add(WorkspacePermission.WORKSPACE_VIEW))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    private void assertDenied(UUID workspaceId, Reason reason) {
        assertThatThrownBy(() -> service.authorize(USER, workspaceId))
                .isInstanceOfSatisfying(WorkspaceAccessDeniedException.class, denied -> {
                    assertThat(denied.reason()).isEqualTo(reason);
                    assertThat(denied.workspaceId()).isEqualTo(workspaceId);
                });
    }

    private Workspace workspace(boolean active) {
        Workspace workspace = Workspace.create(UUID.randomUUID(), "Empresa", T0);
        if (!active) {
            workspace.deactivate(T0);
        }
        workspaces.put(workspace.id(), workspace);
        return workspace;
    }

    private void member(Workspace workspace, WorkspaceRole role, boolean active) {
        WorkspaceMembership membership = WorkspaceMembership.grant(workspace.id(), USER, role, T0);
        if (!active) {
            membership.deactivate(T0);
        }
        memberships.put(List.of(workspace.id(), USER), membership);
    }

    private final class InMemoryWorkspaces implements WorkspaceRepository {

        @Override
        public void create(Workspace workspace) {
            workspaces.put(workspace.id(), workspace);
        }

        @Override
        public Optional<Workspace> findById(UUID id) {
            return Optional.ofNullable(workspaces.get(id));
        }

        @Override
        public void update(Workspace workspace) {
            workspaces.put(workspace.id(), workspace);
        }
    }

    private final class InMemoryMemberships implements WorkspaceMembershipRepository {

        @Override
        public void create(WorkspaceMembership membership) {
            memberships.put(List.of(membership.workspaceId(), membership.userId()), membership);
        }

        @Override
        public Optional<WorkspaceMembership> findByWorkspaceIdAndUserId(UUID workspaceId, UUID userId) {
            return Optional.ofNullable(memberships.get(List.of(workspaceId, userId)));
        }

        @Override
        public List<AccessibleWorkspace> findAccessibleByUserId(UUID userId, PageQuery page) {
            return List.of();
        }

        @Override
        public void update(WorkspaceMembership membership) {
            create(membership);
        }
    }
}

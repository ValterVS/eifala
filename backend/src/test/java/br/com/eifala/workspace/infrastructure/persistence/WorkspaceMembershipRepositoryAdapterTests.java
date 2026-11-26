package br.com.eifala.workspace.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.PersistenceFixtures;
import br.com.eifala.PersistenceIntegrationTest;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.shared.application.AggregateNotFoundException;
import br.com.eifala.shared.application.PageQuery;
import br.com.eifala.workspace.application.port.AccessibleWorkspace;
import br.com.eifala.workspace.application.port.WorkspaceMembershipRepository;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.MembershipStatus;
import br.com.eifala.workspace.domain.Workspace;
import br.com.eifala.workspace.domain.WorkspaceMembership;
import br.com.eifala.workspace.domain.WorkspaceRole;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@PersistenceIntegrationTest
class WorkspaceMembershipRepositoryAdapterTests {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");
    private static final PageQuery PAGE = PageQuery.first(50);

    @Autowired
    private WorkspaceMembershipRepository memberships;

    @Autowired
    private WorkspaceRepository workspaces;

    @Autowired
    private UserRepository users;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void persistsAndRetrievesMembershipByWorkspaceAndUser() {
        Workspace workspace = createWorkspace("Clínica");
        UUID user = PersistenceFixtures.createUser(users, T0).id();

        memberships.create(WorkspaceMembership.grant(workspace.id(), user, WorkspaceRole.ADMIN, T0));

        WorkspaceMembership found = memberships.findByWorkspaceIdAndUserId(workspace.id(), user).orElseThrow();
        assertThat(found.role()).isEqualTo(WorkspaceRole.ADMIN);
        assertThat(found.status()).isEqualTo(MembershipStatus.ACTIVE);
        assertThat(memberships.findByWorkspaceIdAndUserId(UUID.randomUUID(), user)).isEmpty();
        assertThat(memberships.findByWorkspaceIdAndUserId(workspace.id(), UUID.randomUUID())).isEmpty();
    }

    @Test
    void aUserCanHaveDifferentRolesInDifferentWorkspaces() {
        Workspace a = createWorkspace("Empresa A");
        Workspace b = createWorkspace("Empresa B");
        UUID user = PersistenceFixtures.createUser(users, T0).id();

        memberships.create(WorkspaceMembership.grant(a.id(), user, WorkspaceRole.OWNER, T0));
        memberships.create(WorkspaceMembership.grant(b.id(), user, WorkspaceRole.AGENT, T0));

        assertThat(memberships.findAccessibleByUserId(user, PAGE)).containsExactly(
                new AccessibleWorkspace(a.id(), "Empresa A", WorkspaceRole.OWNER),
                new AccessibleWorkspace(b.id(), "Empresa B", WorkspaceRole.AGENT));
    }

    @Test
    void aSecondMembershipForTheSamePairIsRejectedWithoutOverwriting() {
        Workspace workspace = createWorkspace("Única");
        UUID user = PersistenceFixtures.createUser(users, T0).id();
        memberships.create(WorkspaceMembership.grant(workspace.id(), user, WorkspaceRole.AGENT, T0));

        assertThatThrownBy(() -> memberships.create(
                WorkspaceMembership.grant(workspace.id(), user, WorkspaceRole.OWNER, T0)))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(memberships.findByWorkspaceIdAndUserId(workspace.id(), user).orElseThrow().role())
                .isEqualTo(WorkspaceRole.AGENT);
    }

    @Test
    void membershipsRequireExistingUsersAndWorkspaces() {
        Workspace workspace = createWorkspace("Real");
        UUID user = PersistenceFixtures.createUser(users, T0).id();

        assertThatThrownBy(() -> memberships.create(
                WorkspaceMembership.grant(workspace.id(), UUID.randomUUID(), WorkspaceRole.AGENT, T0)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> memberships.create(
                WorkspaceMembership.grant(UUID.randomUUID(), user, WorkspaceRole.AGENT, T0)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void accessibleWorkspacesExcludeInactiveMembershipsInactiveWorkspacesAndOtherUsers() {
        UUID user = PersistenceFixtures.createUser(users, T0).id();
        UUID otherUser = PersistenceFixtures.createUser(users, T0).id();
        Workspace active = createWorkspace("Ativa");
        Workspace revoked = createWorkspace("Vínculo revogado");
        Workspace disabled = createWorkspace("Empresa desativada");
        Workspace foreign = createWorkspace("Outra pessoa");
        memberships.create(WorkspaceMembership.grant(active.id(), user, WorkspaceRole.AGENT, T0));
        WorkspaceMembership revokedMembership = WorkspaceMembership.grant(revoked.id(), user, WorkspaceRole.ADMIN, T0);
        memberships.create(revokedMembership);
        memberships.create(WorkspaceMembership.grant(disabled.id(), user, WorkspaceRole.OWNER, T0));
        memberships.create(WorkspaceMembership.grant(foreign.id(), otherUser, WorkspaceRole.OWNER, T0));

        revokedMembership.deactivate(T0.plusSeconds(1));
        memberships.update(revokedMembership);
        disabled.deactivate(T0.plusSeconds(1));
        workspaces.update(disabled);

        assertThat(memberships.findAccessibleByUserId(user, PAGE))
                .extracting(AccessibleWorkspace::workspaceId)
                .containsExactly(active.id());
    }

    @Test
    void updatesRoleAndStatusInPlace() {
        Workspace workspace = createWorkspace("Papéis");
        UUID user = PersistenceFixtures.createUser(users, T0).id();
        WorkspaceMembership membership = WorkspaceMembership.grant(workspace.id(), user, WorkspaceRole.OWNER, T0);
        memberships.create(membership);

        membership.changeRole(WorkspaceRole.AGENT, T0.plusSeconds(1));
        memberships.update(membership);
        assertThat(memberships.findByWorkspaceIdAndUserId(workspace.id(), user).orElseThrow().role())
                .isEqualTo(WorkspaceRole.AGENT);

        membership.deactivate(T0.plusSeconds(2));
        memberships.update(membership);
        WorkspaceMembership found = memberships.findByWorkspaceIdAndUserId(workspace.id(), user).orElseThrow();
        assertThat(found.status()).isEqualTo(MembershipStatus.INACTIVE);
        assertThat(found.updatedAt()).isEqualTo(T0.plusSeconds(2));
    }

    @Test
    void updateOfUnknownMembershipFails() {
        assertThatThrownBy(() -> memberships.update(
                WorkspaceMembership.grant(UUID.randomUUID(), UUID.randomUUID(), WorkspaceRole.AGENT, T0)))
                .isInstanceOf(AggregateNotFoundException.class);
    }

    @Test
    void databaseRejectsRewritingTheMembershipIdentity() {
        Workspace a = createWorkspace("Origem");
        Workspace b = createWorkspace("Destino");
        UUID user = PersistenceFixtures.createUser(users, T0).id();
        UUID otherUser = PersistenceFixtures.createUser(users, T0).id();
        memberships.create(WorkspaceMembership.grant(a.id(), user, WorkspaceRole.AGENT, T0));

        assertThatThrownBy(() -> jdbc.update("update workspace_memberships set workspace_id = ?"
                + " where workspace_id = ? and user_id = ?", b.id(), a.id(), user))
                .hasMessageContaining("immutable");
        assertThatThrownBy(() -> jdbc.update("update workspace_memberships set user_id = ?"
                + " where workspace_id = ? and user_id = ?", otherUser, a.id(), user))
                .hasMessageContaining("immutable");
        assertThatThrownBy(() -> jdbc.update("update workspace_memberships set role = 'SUPER_ADMIN'"
                + " where workspace_id = ? and user_id = ?", a.id(), user))
                .hasMessageContaining("ck_workspace_memberships_role");
    }

    private Workspace createWorkspace(String name) {
        Workspace workspace = Workspace.create(UUID.randomUUID(), name, T0);
        workspaces.create(workspace);
        return workspace;
    }
}

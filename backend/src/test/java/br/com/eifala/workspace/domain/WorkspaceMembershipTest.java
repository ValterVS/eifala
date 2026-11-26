package br.com.eifala.workspace.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class WorkspaceMembershipTest {

    private static final UUID WORKSPACE_A = UUID.randomUUID();
    private static final UUID WORKSPACE_B = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");
    private static final Instant T1 = T0.plusSeconds(60);

    @Test
    void grantsActiveMembership() {
        WorkspaceMembership membership = WorkspaceMembership.grant(WORKSPACE_A, USER, WorkspaceRole.AGENT, T0);

        assertThat(membership.workspaceId()).isEqualTo(WORKSPACE_A);
        assertThat(membership.userId()).isEqualTo(USER);
        assertThat(membership.role()).isEqualTo(WorkspaceRole.AGENT);
        assertThat(membership.status()).isEqualTo(MembershipStatus.ACTIVE);
        assertThat(membership.createdAt()).isEqualTo(T0);
        assertThat(membership.updatedAt()).isEqualTo(T0);
        assertThat(membership.permissions()).containsExactly(WorkspacePermission.WORKSPACE_VIEW);
    }

    @Test
    void rejectsMissingOrNilIdentifiers() {
        assertThatThrownBy(() -> WorkspaceMembership.grant(null, USER, WorkspaceRole.OWNER, T0))
                .hasMessage("workspaceId is required");
        assertThatThrownBy(() -> WorkspaceMembership.grant(WORKSPACE_A, new UUID(0, 0), WorkspaceRole.OWNER, T0))
                .hasMessage("userId must not be the nil UUID");
        assertThatThrownBy(() -> WorkspaceMembership.grant(WORKSPACE_A, USER, null, T0))
                .hasMessage("role is required");
        assertThatThrownBy(() -> WorkspaceMembership.restore(WORKSPACE_A, USER, WorkspaceRole.OWNER,
                MembershipStatus.ACTIVE, T1, T0)).hasMessage("updatedAt must not be before createdAt");
    }

    @Test
    void rolesAreSpecificToEachWorkspace() {
        WorkspaceMembership ownerInA = WorkspaceMembership.grant(WORKSPACE_A, USER, WorkspaceRole.OWNER, T0);
        WorkspaceMembership agentInB = WorkspaceMembership.grant(WORKSPACE_B, USER, WorkspaceRole.AGENT, T0);

        assertThat(ownerInA.role()).isEqualTo(WorkspaceRole.OWNER);
        assertThat(agentInB.role()).isEqualTo(WorkspaceRole.AGENT);
        assertThat(ownerInA).isNotEqualTo(agentInB);
    }

    @Test
    void identityIsTheWorkspaceAndUserPair() {
        WorkspaceMembership original = WorkspaceMembership.grant(WORKSPACE_A, USER, WorkspaceRole.OWNER, T0);
        WorkspaceMembership sameLink = WorkspaceMembership.restore(WORKSPACE_A, USER, WorkspaceRole.AGENT,
                MembershipStatus.INACTIVE, T0, T1);

        assertThat(original).isEqualTo(sameLink).hasSameHashCodeAs(sameLink);
    }

    @Test
    void changingTheRoleReplacesThePreviousOne() {
        WorkspaceMembership membership = WorkspaceMembership.grant(WORKSPACE_A, USER, WorkspaceRole.OWNER, T0);

        membership.changeRole(WorkspaceRole.AGENT, T1);

        assertThat(membership.role()).isEqualTo(WorkspaceRole.AGENT);
        assertThat(membership.updatedAt()).isEqualTo(T1);
        assertThat(membership.workspaceId()).isEqualTo(WORKSPACE_A);
        assertThat(membership.userId()).isEqualTo(USER);
        assertThatThrownBy(() -> membership.changeRole(WorkspaceRole.AGENT, T1))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void inactiveMembershipGrantsNoPermissionAndCannotChangeRole() {
        WorkspaceMembership membership = WorkspaceMembership.grant(WORKSPACE_A, USER, WorkspaceRole.OWNER, T0);

        membership.deactivate(T1);

        assertThat(membership.isActive()).isFalse();
        assertThat(membership.permissions()).isEmpty();
        assertThatThrownBy(() -> membership.changeRole(WorkspaceRole.ADMIN, T1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Membership must be ACTIVE to change its role");
        assertThatThrownBy(() -> membership.deactivate(T1)).isInstanceOf(IllegalStateException.class);

        membership.reactivate(T1);
        assertThat(membership.permissions()).containsExactly(WorkspacePermission.WORKSPACE_VIEW);
    }

    @Test
    void rejectsChangesBackInTimeWithoutPartialUpdates() {
        WorkspaceMembership membership = WorkspaceMembership.grant(WORKSPACE_A, USER, WorkspaceRole.OWNER, T1);

        assertThatThrownBy(() -> membership.changeRole(WorkspaceRole.AGENT, T0))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(membership.role()).isEqualTo(WorkspaceRole.OWNER);
        assertThat(membership.updatedAt()).isEqualTo(T1);
    }

    @ParameterizedTest
    @EnumSource(WorkspaceRole.class)
    void everyRoleDeclaresItsPermissionsExplicitly(WorkspaceRole role) {
        assertThat(role.permissions()).isNotNull().contains(WorkspacePermission.WORKSPACE_VIEW);
        assertThat(role.grants(WorkspacePermission.WORKSPACE_VIEW)).isTrue();
    }

    @Test
    void permissionSetsCannotBeUsedToEscalateRoles() {
        var agentPermissions = WorkspaceRole.AGENT.permissions();
        agentPermissions.clear();

        assertThat(WorkspaceRole.AGENT.permissions()).containsExactly(WorkspacePermission.WORKSPACE_VIEW);
    }
}

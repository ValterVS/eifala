package br.com.eifala.workspace.domain;

import static br.com.eifala.shared.domain.DomainChecks.requireId;
import static br.com.eifala.shared.domain.DomainChecks.requireNonNull;
import static br.com.eifala.shared.domain.DomainChecks.requireNotBefore;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Link between a user and a workspace, carrying the user's role in that workspace. Identified by
 * the pair (workspaceId, userId), which never changes. The user is referenced by id only: the
 * workspace module does not know the identity model.
 *
 * <p>Memberships are never deleted: conversations and messages keep referencing the agents who
 * handled them, so access is revoked by {@link #deactivate} instead. An inactive membership grants
 * no permission, but stays valid as a historical reference.
 *
 * <p>Ownership policy (enforced by future member-administration use cases, not by this class, because
 * it depends on other memberships): a change must never leave a workspace without an active OWNER.
 */
public final class WorkspaceMembership {

    private final UUID workspaceId;
    private final UUID userId;
    private final Instant createdAt;
    private WorkspaceRole role;
    private MembershipStatus status;
    private Instant updatedAt;

    private WorkspaceMembership(UUID workspaceId, UUID userId, WorkspaceRole role, MembershipStatus status,
            Instant createdAt, Instant updatedAt) {
        this.workspaceId = requireId(workspaceId, "workspaceId");
        this.userId = requireId(userId, "userId");
        this.role = requireNonNull(role, "role");
        this.status = requireNonNull(status, "status");
        this.createdAt = requireNonNull(createdAt, "createdAt");
        this.updatedAt = requireNotBefore(updatedAt, "updatedAt", createdAt, "createdAt");
    }

    /** Grants a user a role in a workspace. The membership starts active. */
    public static WorkspaceMembership grant(UUID workspaceId, UUID userId, WorkspaceRole role, Instant createdAt) {
        return new WorkspaceMembership(workspaceId, userId, role, MembershipStatus.ACTIVE, createdAt, createdAt);
    }

    /** Reconstitutes a membership from previously stored state, validating every invariant. */
    public static WorkspaceMembership restore(UUID workspaceId, UUID userId, WorkspaceRole role,
            MembershipStatus status, Instant createdAt, Instant updatedAt) {
        return new WorkspaceMembership(workspaceId, userId, role, status, createdAt, updatedAt);
    }

    /** Changes the role of an active membership. The previous role stops applying immediately. */
    public void changeRole(WorkspaceRole newRole, Instant at) {
        WorkspaceRole validRole = requireNonNull(newRole, "role");
        Instant validAt = requireNotBefore(at, "at", updatedAt, "updatedAt");
        if (status != MembershipStatus.ACTIVE) {
            throw new IllegalStateException("Membership must be ACTIVE to change its role");
        }
        if (validRole == role) {
            throw new IllegalStateException("Membership already has role " + role);
        }
        this.role = validRole;
        this.updatedAt = validAt;
    }

    public void deactivate(Instant at) {
        changeStatus(MembershipStatus.ACTIVE, MembershipStatus.INACTIVE, at);
    }

    public void reactivate(Instant at) {
        changeStatus(MembershipStatus.INACTIVE, MembershipStatus.ACTIVE, at);
    }

    private void changeStatus(MembershipStatus expected, MembershipStatus target, Instant at) {
        Instant validAt = requireNotBefore(at, "at", updatedAt, "updatedAt");
        if (status != expected) {
            throw new IllegalStateException("Membership must be " + expected + " to become " + target);
        }
        this.status = target;
        this.updatedAt = validAt;
    }

    public boolean isActive() {
        return status == MembershipStatus.ACTIVE;
    }

    /**
     * Permissions currently granted by this membership alone: none when it is inactive. Callers must
     * also check that the workspace itself is active.
     */
    public Set<WorkspacePermission> permissions() {
        return isActive() ? role.permissions() : EnumSet.noneOf(WorkspacePermission.class);
    }

    public UUID workspaceId() {
        return workspaceId;
    }

    public UUID userId() {
        return userId;
    }

    public WorkspaceRole role() {
        return role;
    }

    public MembershipStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof WorkspaceMembership membership
                && workspaceId.equals(membership.workspaceId)
                && userId.equals(membership.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(workspaceId, userId);
    }

    @Override
    public String toString() {
        return "WorkspaceMembership[workspaceId=" + workspaceId + ", userId=" + userId + ", role=" + role
                + ", status=" + status + "]";
    }
}

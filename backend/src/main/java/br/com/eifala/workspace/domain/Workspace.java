package br.com.eifala.workspace.domain;

import static br.com.eifala.shared.domain.DomainChecks.requireId;
import static br.com.eifala.shared.domain.DomainChecks.requireNonNull;
import static br.com.eifala.shared.domain.DomainChecks.requireNotBefore;
import static br.com.eifala.shared.domain.DomainChecks.requireText;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A company or organization using Ei, fala!. The workspace is the data isolation boundary:
 * every other aggregate references it by {@code workspaceId}.
 *
 * <p>Transitions: {@link #deactivate} requires {@code ACTIVE}; {@link #reactivate} requires
 * {@code INACTIVE}. Repeating a transition is rejected so callers notice inconsistent flows.
 * Deactivation is recorded here only; application operations will have to honor it later.
 */
public final class Workspace {

    private final UUID id;
    private final Instant createdAt;
    private String name;
    private WorkspaceStatus status;
    private Instant updatedAt;

    private Workspace(UUID id, String name, WorkspaceStatus status, Instant createdAt, Instant updatedAt) {
        this.id = requireId(id, "id");
        this.name = requireText(name, "name");
        this.status = requireNonNull(status, "status");
        this.createdAt = requireNonNull(createdAt, "createdAt");
        this.updatedAt = requireNotBefore(updatedAt, "updatedAt", createdAt, "createdAt");
    }

    /** Creates a new, active workspace. */
    public static Workspace create(UUID id, String name, Instant createdAt) {
        return new Workspace(id, name, WorkspaceStatus.ACTIVE, createdAt, createdAt);
    }

    /** Reconstitutes a workspace from previously stored state, validating every invariant. */
    public static Workspace restore(UUID id, String name, WorkspaceStatus status, Instant createdAt, Instant updatedAt) {
        return new Workspace(id, name, status, createdAt, updatedAt);
    }

    public void rename(String newName, Instant at) {
        String validName = requireText(newName, "name");
        Instant validAt = requireNotBefore(at, "at", updatedAt, "updatedAt");
        this.name = validName;
        this.updatedAt = validAt;
    }

    public void deactivate(Instant at) {
        changeStatus(WorkspaceStatus.ACTIVE, WorkspaceStatus.INACTIVE, at);
    }

    public void reactivate(Instant at) {
        changeStatus(WorkspaceStatus.INACTIVE, WorkspaceStatus.ACTIVE, at);
    }

    private void changeStatus(WorkspaceStatus expected, WorkspaceStatus target, Instant at) {
        Instant validAt = requireNotBefore(at, "at", updatedAt, "updatedAt");
        if (status != expected) {
            throw new IllegalStateException("Workspace must be " + expected + " to become " + target);
        }
        this.status = target;
        this.updatedAt = validAt;
    }

    public boolean isActive() {
        return status == WorkspaceStatus.ACTIVE;
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public WorkspaceStatus status() {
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
        return other instanceof Workspace workspace && id.equals(workspace.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Workspace[id=" + id + ", status=" + status + "]";
    }
}

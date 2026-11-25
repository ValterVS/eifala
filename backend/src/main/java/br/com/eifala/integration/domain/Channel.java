package br.com.eifala.integration.domain;

import static br.com.eifala.shared.domain.DomainChecks.requireId;
import static br.com.eifala.shared.domain.DomainChecks.requireNonNull;
import static br.com.eifala.shared.domain.DomainChecks.requireNotBefore;
import static br.com.eifala.shared.domain.DomainChecks.requireText;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A communication channel instance owned by a workspace (for example, "WhatsApp Comercial").
 *
 * <p>Holds no provider credentials, phone numbers or API settings, and implies no connectivity.
 * New channels start {@code ACTIVE} (administratively enabled). {@link #activate} requires
 * {@code INACTIVE} and {@link #deactivate} requires {@code ACTIVE}.
 */
public final class Channel {

    private final UUID id;
    private final UUID workspaceId;
    private final ChannelType type;
    private final Instant createdAt;
    private String name;
    private ChannelStatus status;
    private Instant updatedAt;

    private Channel(UUID id, UUID workspaceId, String name, ChannelType type, ChannelStatus status,
            Instant createdAt, Instant updatedAt) {
        this.id = requireId(id, "id");
        this.workspaceId = requireId(workspaceId, "workspaceId");
        this.name = requireText(name, "name");
        this.type = requireNonNull(type, "type");
        this.status = requireNonNull(status, "status");
        this.createdAt = requireNonNull(createdAt, "createdAt");
        this.updatedAt = requireNotBefore(updatedAt, "updatedAt", createdAt, "createdAt");
    }

    /** Creates an administratively enabled channel. */
    public static Channel create(UUID id, UUID workspaceId, String name, ChannelType type, Instant createdAt) {
        return new Channel(id, workspaceId, name, type, ChannelStatus.ACTIVE, createdAt, createdAt);
    }

    /** Reconstitutes a channel from previously stored state, validating every invariant. */
    public static Channel restore(UUID id, UUID workspaceId, String name, ChannelType type, ChannelStatus status,
            Instant createdAt, Instant updatedAt) {
        return new Channel(id, workspaceId, name, type, status, createdAt, updatedAt);
    }

    public void rename(String newName, Instant at) {
        String validName = requireText(newName, "name");
        Instant validAt = requireNotBefore(at, "at", updatedAt, "updatedAt");
        this.name = validName;
        this.updatedAt = validAt;
    }

    public void activate(Instant at) {
        changeStatus(ChannelStatus.INACTIVE, ChannelStatus.ACTIVE, at);
    }

    public void deactivate(Instant at) {
        changeStatus(ChannelStatus.ACTIVE, ChannelStatus.INACTIVE, at);
    }

    private void changeStatus(ChannelStatus expected, ChannelStatus target, Instant at) {
        Instant validAt = requireNotBefore(at, "at", updatedAt, "updatedAt");
        if (status != expected) {
            throw new IllegalStateException("Channel must be " + expected + " to become " + target);
        }
        this.status = target;
        this.updatedAt = validAt;
    }

    public boolean isActive() {
        return status == ChannelStatus.ACTIVE;
    }

    public UUID id() {
        return id;
    }

    public UUID workspaceId() {
        return workspaceId;
    }

    public String name() {
        return name;
    }

    public ChannelType type() {
        return type;
    }

    public ChannelStatus status() {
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
        return other instanceof Channel channel && id.equals(channel.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Channel[id=" + id + ", workspaceId=" + workspaceId + ", type=" + type + ", status=" + status + "]";
    }
}

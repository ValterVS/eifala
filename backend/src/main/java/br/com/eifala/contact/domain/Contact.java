package br.com.eifala.contact.domain;

import static br.com.eifala.shared.domain.DomainChecks.requireId;
import static br.com.eifala.shared.domain.DomainChecks.requireNonNull;
import static br.com.eifala.shared.domain.DomainChecks.requireNotBefore;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A person who talks to a workspace. The contact's identity is the internal {@code id}; it is
 * never a phone number or a channel-specific identifier. Resolving an external sender (for
 * example a WhatsApp number) to a contact will require a per-channel contact identity, which is
 * planned for later stages.
 */
public final class Contact {

    private final UUID id;
    private final UUID workspaceId;
    private final Instant createdAt;
    private ContactDetails details;
    private Instant updatedAt;

    private Contact(UUID id, UUID workspaceId, ContactDetails details, Instant createdAt, Instant updatedAt) {
        this.id = requireId(id, "id");
        this.workspaceId = requireId(workspaceId, "workspaceId");
        this.details = requireNonNull(details, "details");
        this.createdAt = requireNonNull(createdAt, "createdAt");
        this.updatedAt = requireNotBefore(updatedAt, "updatedAt", createdAt, "createdAt");
    }

    /** Creates a contact. Use {@link ContactDetails#empty()} when nothing is known yet. */
    public static Contact create(UUID id, UUID workspaceId, ContactDetails details, Instant createdAt) {
        return new Contact(id, workspaceId, details, createdAt, createdAt);
    }

    /** Reconstitutes a contact from previously stored state, validating every invariant. */
    public static Contact restore(UUID id, UUID workspaceId, ContactDetails details, Instant createdAt,
            Instant updatedAt) {
        return new Contact(id, workspaceId, details, createdAt, updatedAt);
    }

    /**
     * Replaces the known details as a whole. Absent values in {@code newDetails} clear the
     * corresponding detail; nothing is inferred or kept implicitly.
     */
    public void updateDetails(ContactDetails newDetails, Instant at) {
        ContactDetails validDetails = requireNonNull(newDetails, "details");
        Instant validAt = requireNotBefore(at, "at", updatedAt, "updatedAt");
        this.details = validDetails;
        this.updatedAt = validAt;
    }

    public UUID id() {
        return id;
    }

    public UUID workspaceId() {
        return workspaceId;
    }

    public ContactDetails details() {
        return details;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Contact contact && id.equals(contact.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    /** Never includes personal details. */
    @Override
    public String toString() {
        return "Contact[id=" + id + ", workspaceId=" + workspaceId + "]";
    }
}

package br.com.eifala.conversation.domain;

import static br.com.eifala.shared.domain.DomainChecks.requireId;
import static br.com.eifala.shared.domain.DomainChecks.requireNonNull;
import static br.com.eifala.shared.domain.DomainChecks.requireNotBefore;
import static br.com.eifala.shared.domain.DomainChecks.requireSameWorkspace;

import br.com.eifala.contact.domain.Contact;
import br.com.eifala.integration.domain.Channel;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A support session between a contact and a workspace through one channel.
 *
 * <p>Invariants:
 * <ul>
 *   <li>{@code workspaceId}, {@code contactId} and {@code channelId} are required and never change.</li>
 *   <li>{@code HUMAN_HANDLING} always has an assigned agent; {@code AI_HANDLING} and
 *       {@code WAITING_FOR_HUMAN} never have one.</li>
 *   <li>{@code closedAt} is present if and only if the status is {@code CLOSED}.</li>
 *   <li>{@code CLOSED} is terminal: it accepts no transitions and cannot be reopened. A later
 *       session is a new conversation.</li>
 *   <li>When closed, {@code assignedAgentId} keeps the agent who was responsible at closing time
 *       (absent if no human was handling it). It is a snapshot, not an audit trail.</li>
 * </ul>
 *
 * <p>Every operation validates its arguments and the current state before changing anything, so
 * a rejected operation leaves the conversation untouched. Agents are referenced by identifier only.
 */
public final class Conversation {

    private final UUID id;
    private final UUID workspaceId;
    private final UUID contactId;
    private final UUID channelId;
    private final Instant createdAt;
    private ConversationStatus status;
    private UUID assignedAgentId;
    private Instant updatedAt;
    private Instant closedAt;

    private Conversation(UUID id, UUID workspaceId, UUID contactId, UUID channelId, ConversationStatus status,
            UUID assignedAgentId, Instant createdAt, Instant updatedAt, Instant closedAt) {
        this.id = requireId(id, "id");
        this.workspaceId = requireId(workspaceId, "workspaceId");
        this.contactId = requireId(contactId, "contactId");
        this.channelId = requireId(channelId, "channelId");
        this.status = requireNonNull(status, "status");
        this.createdAt = requireNonNull(createdAt, "createdAt");
        this.updatedAt = requireNotBefore(updatedAt, "updatedAt", createdAt, "createdAt");
        this.assignedAgentId = validAssignment(status, assignedAgentId);
        this.closedAt = validClosedAt(status, closedAt, createdAt, updatedAt);
    }

    /** Starts a conversation handled by AI. Contact and channel must share a workspace. */
    public static Conversation startWithAi(UUID id, Contact contact, Channel channel, Instant at) {
        return start(id, contact, channel, ConversationStatus.AI_HANDLING, at);
    }

    /** Starts a conversation directly in the human queue. Contact and channel must share a workspace. */
    public static Conversation startWaitingForHuman(UUID id, Contact contact, Channel channel, Instant at) {
        return start(id, contact, channel, ConversationStatus.WAITING_FOR_HUMAN, at);
    }

    private static Conversation start(UUID id, Contact contact, Channel channel, ConversationStatus status,
            Instant at) {
        requireNonNull(contact, "contact");
        requireNonNull(channel, "channel");
        requireSameWorkspace(contact.workspaceId(), channel.workspaceId(), "Channel");
        return new Conversation(id, contact.workspaceId(), contact.id(), channel.id(), status, null, at, at, null);
    }

    /** Reconstitutes a conversation from previously stored state, validating every invariant. */
    public static Conversation restore(UUID id, UUID workspaceId, UUID contactId, UUID channelId,
            ConversationStatus status, UUID assignedAgentId, Instant createdAt, Instant updatedAt, Instant closedAt) {
        return new Conversation(id, workspaceId, contactId, channelId, status, assignedAgentId, createdAt, updatedAt,
                closedAt);
    }

    /** AI_HANDLING -> WAITING_FOR_HUMAN. */
    public void requestHuman(Instant at) {
        Instant validAt = validTransitionInstant(at);
        requireStatus(ConversationStatus.AI_HANDLING, "request a human");
        this.status = ConversationStatus.WAITING_FOR_HUMAN;
        this.updatedAt = validAt;
    }

    /** WAITING_FOR_HUMAN -> HUMAN_HANDLING, assigning the given agent. */
    public void assignAgent(UUID agentId, Instant at) {
        UUID validAgentId = requireId(agentId, "agentId");
        Instant validAt = validTransitionInstant(at);
        requireStatus(ConversationStatus.WAITING_FOR_HUMAN, "assign an agent");
        this.status = ConversationStatus.HUMAN_HANDLING;
        this.assignedAgentId = validAgentId;
        this.updatedAt = validAt;
    }

    /** Within HUMAN_HANDLING, hands responsibility to a different agent. */
    public void transferTo(UUID agentId, Instant at) {
        UUID validAgentId = requireId(agentId, "agentId");
        Instant validAt = validTransitionInstant(at);
        requireStatus(ConversationStatus.HUMAN_HANDLING, "transfer");
        if (validAgentId.equals(assignedAgentId)) {
            throw new IllegalArgumentException("agentId is already assigned to this conversation");
        }
        this.assignedAgentId = validAgentId;
        this.updatedAt = validAt;
    }

    /** HUMAN_HANDLING -> AI_HANDLING, removing the active assignment. */
    public void returnToAi(Instant at) {
        Instant validAt = validTransitionInstant(at);
        requireStatus(ConversationStatus.HUMAN_HANDLING, "return to AI");
        this.status = ConversationStatus.AI_HANDLING;
        this.assignedAgentId = null;
        this.updatedAt = validAt;
    }

    /** Any open status -> CLOSED. The responsible agent, if any, is kept as a snapshot. */
    public void close(Instant at) {
        Instant validAt = validTransitionInstant(at);
        if (isClosed()) {
            throw new IllegalStateException("Conversation is already closed");
        }
        this.status = ConversationStatus.CLOSED;
        this.closedAt = validAt;
        this.updatedAt = validAt;
    }

    /**
     * Whether the current state allows automated (AI) handling. This is domain eligibility only;
     * it does not replace concurrency control, authorization or a state re-check when a message is
     * actually sent.
     */
    public boolean isAiHandling() {
        return status == ConversationStatus.AI_HANDLING;
    }

    public boolean isOpen() {
        return status != ConversationStatus.CLOSED;
    }

    public boolean isClosed() {
        return status == ConversationStatus.CLOSED;
    }

    private Instant validTransitionInstant(Instant at) {
        return requireNotBefore(at, "at", updatedAt, "updatedAt");
    }

    private void requireStatus(ConversationStatus expected, String action) {
        if (status != expected) {
            throw new IllegalStateException("Cannot " + action + " when conversation is " + status);
        }
    }

    private static UUID validAssignment(ConversationStatus status, UUID assignedAgentId) {
        return switch (status) {
            case HUMAN_HANDLING -> requireId(assignedAgentId, "assignedAgentId");
            case AI_HANDLING, WAITING_FOR_HUMAN -> {
                if (assignedAgentId != null) {
                    throw new IllegalArgumentException("assignedAgentId must be absent when conversation is " + status);
                }
                yield null;
            }
            case CLOSED -> assignedAgentId == null ? null : requireId(assignedAgentId, "assignedAgentId");
        };
    }

    private static Instant validClosedAt(ConversationStatus status, Instant closedAt, Instant createdAt,
            Instant updatedAt) {
        if (status != ConversationStatus.CLOSED) {
            if (closedAt != null) {
                throw new IllegalArgumentException("closedAt must be absent for an open conversation");
            }
            return null;
        }
        requireNotBefore(closedAt, "closedAt", createdAt, "createdAt");
        requireNotBefore(updatedAt, "updatedAt", closedAt, "closedAt");
        return closedAt;
    }

    public UUID id() {
        return id;
    }

    public UUID workspaceId() {
        return workspaceId;
    }

    public UUID contactId() {
        return contactId;
    }

    public UUID channelId() {
        return channelId;
    }

    public ConversationStatus status() {
        return status;
    }

    public Optional<UUID> assignedAgentId() {
        return Optional.ofNullable(assignedAgentId);
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public Optional<Instant> closedAt() {
        return Optional.ofNullable(closedAt);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Conversation conversation && id.equals(conversation.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Conversation[id=" + id + ", workspaceId=" + workspaceId + ", status=" + status + "]";
    }
}

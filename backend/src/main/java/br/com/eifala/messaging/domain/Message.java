package br.com.eifala.messaging.domain;

import static br.com.eifala.shared.domain.DomainChecks.requireId;
import static br.com.eifala.shared.domain.DomainChecks.requireNonBlank;
import static br.com.eifala.shared.domain.DomainChecks.requireNonNull;
import static br.com.eifala.shared.domain.DomainChecks.requireNotBefore;
import static br.com.eifala.shared.domain.DomainChecks.requireSameWorkspace;

import br.com.eifala.contact.domain.Contact;
import br.com.eifala.conversation.domain.Conversation;
import br.com.eifala.conversation.domain.ConversationStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * An immutable text message within a conversation.
 *
 * <p>Timestamps:
 * <ul>
 *   <li>{@code occurredAt}: when the message happened at its source (for inbound messages, the
 *       time reported by the channel; for outbound, when it was produced).</li>
 *   <li>{@code recordedAt}: when Ei, fala! registered it.</li>
 * </ul>
 * Messages may arrive late or out of order, so {@code occurredAt} may be arbitrarily earlier than
 * {@code recordedAt} and earlier than other messages. It may be later than {@code recordedAt} only
 * within {@link #MAX_CLOCK_SKEW}, which absorbs clock differences between systems.
 *
 * <p>An {@code OUTBOUND} message was produced by the system; it is not necessarily sent or
 * delivered. Delivery tracking is out of scope for now.
 */
public final class Message {

    /** Tolerated difference between the source clock and Ei, fala!'s clock. */
    public static final Duration MAX_CLOCK_SKEW = Duration.ofMinutes(5);

    private final UUID id;
    private final UUID workspaceId;
    private final UUID conversationId;
    private final MessageDirection direction;
    private final MessageAuthorType authorType;
    private final UUID authorId;
    private final String content;
    private final Instant occurredAt;
    private final Instant recordedAt;

    private Message(UUID id, UUID workspaceId, UUID conversationId, MessageDirection direction,
            MessageAuthorType authorType, UUID authorId, String content, Instant occurredAt, Instant recordedAt) {
        this.id = requireId(id, "id");
        this.workspaceId = requireId(workspaceId, "workspaceId");
        this.conversationId = requireId(conversationId, "conversationId");
        this.authorType = requireNonNull(authorType, "authorType");
        this.direction = requireNonNull(direction, "direction");
        if (direction != authorType.direction()) {
            throw new IllegalArgumentException(authorType + " messages must be " + authorType.direction());
        }
        this.authorId = validAuthorId(authorType, authorId);
        this.content = requireNonBlank(content, "content");
        this.occurredAt = requireNonNull(occurredAt, "occurredAt");
        this.recordedAt = requireNonNull(recordedAt, "recordedAt");
        if (occurredAt.isAfter(recordedAt.plus(MAX_CLOCK_SKEW))) {
            throw new IllegalArgumentException("occurredAt must not be later than recordedAt plus the clock skew tolerance");
        }
    }

    /**
     * A message received from the conversation's contact. The contact must be the conversation's
     * participant in the same workspace, and the conversation must be open.
     */
    public static Message receivedFromContact(UUID id, Conversation conversation, Contact contact, String content,
            Instant occurredAt, Instant recordedAt) {
        requireNonNull(conversation, "conversation");
        requireNonNull(contact, "contact");
        requireSameWorkspace(conversation.workspaceId(), contact.workspaceId(), "Contact");
        if (!contact.id().equals(conversation.contactId())) {
            throw new IllegalArgumentException("Contact is not the participant of this conversation");
        }
        requireRecordable(conversation, recordedAt);
        if (!conversation.isOpen()) {
            throw new IllegalStateException("Cannot add a message to a closed conversation");
        }
        return new Message(id, conversation.workspaceId(), conversation.id(), MessageDirection.INBOUND,
                MessageAuthorType.CONTACT, contact.id(), content, occurredAt, recordedAt);
    }

    /** A message produced by the AI. The conversation must currently be eligible for AI handling. */
    public static Message producedByAi(UUID id, Conversation conversation, String content, Instant occurredAt,
            Instant recordedAt) {
        requireNonNull(conversation, "conversation");
        requireRecordable(conversation, recordedAt);
        if (!conversation.isAiHandling()) {
            throw new IllegalStateException("AI cannot produce messages when conversation is " + conversation.status());
        }
        return new Message(id, conversation.workspaceId(), conversation.id(), MessageDirection.OUTBOUND,
                MessageAuthorType.AI, null, content, occurredAt, recordedAt);
    }

    /** A message produced by the human agent currently responsible for the conversation. */
    public static Message producedByAgent(UUID id, Conversation conversation, UUID agentId, String content,
            Instant occurredAt, Instant recordedAt) {
        requireNonNull(conversation, "conversation");
        requireId(agentId, "agentId");
        requireRecordable(conversation, recordedAt);
        if (conversation.status() != ConversationStatus.HUMAN_HANDLING) {
            throw new IllegalStateException("Agents cannot produce messages when conversation is " + conversation.status());
        }
        if (!conversation.assignedAgentId().orElseThrow().equals(agentId)) {
            throw new IllegalArgumentException("agentId is not the agent assigned to this conversation");
        }
        return new Message(id, conversation.workspaceId(), conversation.id(), MessageDirection.OUTBOUND,
                MessageAuthorType.HUMAN_AGENT, agentId, content, occurredAt, recordedAt);
    }

    /**
     * Reconstitutes a message from previously stored state. Validates the message's own invariants;
     * conversation-state rules applied at creation time are not re-evaluated.
     */
    public static Message restore(UUID id, UUID workspaceId, UUID conversationId, MessageDirection direction,
            MessageAuthorType authorType, UUID authorId, String content, Instant occurredAt, Instant recordedAt) {
        return new Message(id, workspaceId, conversationId, direction, authorType, authorId, content, occurredAt,
                recordedAt);
    }

    /** A message cannot be registered in a conversation before the conversation itself existed. */
    private static void requireRecordable(Conversation conversation, Instant recordedAt) {
        requireNotBefore(recordedAt, "recordedAt", conversation.createdAt(), "conversation createdAt");
    }

    private static UUID validAuthorId(MessageAuthorType authorType, UUID authorId) {
        if (authorType.requiresAuthorId()) {
            return requireId(authorId, "authorId");
        }
        if (authorId != null) {
            throw new IllegalArgumentException("authorId must be absent for " + authorType + " messages");
        }
        return null;
    }

    public UUID id() {
        return id;
    }

    public UUID workspaceId() {
        return workspaceId;
    }

    public UUID conversationId() {
        return conversationId;
    }

    public MessageDirection direction() {
        return direction;
    }

    public MessageAuthorType authorType() {
        return authorType;
    }

    public Optional<UUID> authorId() {
        return Optional.ofNullable(authorId);
    }

    /** The content exactly as received or produced, including whitespace. */
    public String content() {
        return content;
    }

    public Instant occurredAt() {
        return occurredAt;
    }

    public Instant recordedAt() {
        return recordedAt;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Message message && id.equals(message.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    /** Never includes the message content. */
    @Override
    public String toString() {
        return "Message[id=" + id + ", conversationId=" + conversationId + ", direction=" + direction
                + ", authorType=" + authorType + "]";
    }
}

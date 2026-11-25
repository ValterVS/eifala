package br.com.eifala.messaging.domain;

/** Who authored a message. Each author type implies exactly one direction. */
public enum MessageAuthorType {
    /** The contact; authorId is the contact id. */
    CONTACT(MessageDirection.INBOUND, true),
    /** The AI; there is no user behind it, so authorId is absent. */
    AI(MessageDirection.OUTBOUND, false),
    /** A human agent; authorId is the agent id. */
    HUMAN_AGENT(MessageDirection.OUTBOUND, true);

    private final MessageDirection direction;
    private final boolean requiresAuthorId;

    MessageAuthorType(MessageDirection direction, boolean requiresAuthorId) {
        this.direction = direction;
        this.requiresAuthorId = requiresAuthorId;
    }

    public MessageDirection direction() {
        return direction;
    }

    public boolean requiresAuthorId() {
        return requiresAuthorId;
    }
}

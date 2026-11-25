package br.com.eifala.conversation.domain;

/**
 * Lifecycle of a conversation.
 *
 * <pre>
 * AI_HANDLING       -> WAITING_FOR_HUMAN | CLOSED
 * WAITING_FOR_HUMAN -> HUMAN_HANDLING (agent assigned) | CLOSED
 * HUMAN_HANDLING    -> HUMAN_HANDLING (transfer) | AI_HANDLING | CLOSED
 * CLOSED            -> (terminal)
 * </pre>
 */
public enum ConversationStatus {
    AI_HANDLING,
    WAITING_FOR_HUMAN,
    HUMAN_HANDLING,
    CLOSED
}

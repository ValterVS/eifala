package br.com.eifala.messaging.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.contact.domain.Contact;
import br.com.eifala.contact.domain.ContactDetails;
import br.com.eifala.conversation.domain.Conversation;
import br.com.eifala.integration.domain.Channel;
import br.com.eifala.integration.domain.ChannelType;
import java.lang.reflect.Modifier;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class MessageTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID AGENT_ID = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");
    private static final Instant T1 = T0.plusSeconds(60);
    private static final Instant T2 = T1.plusSeconds(60);

    private static final Contact CONTACT = Contact.create(UUID.randomUUID(), WORKSPACE_ID,
            new ContactDetails("Maria", "+55 11 91234-5678", null), T0);
    private static final Channel CHANNEL =
            Channel.create(UUID.randomUUID(), WORKSPACE_ID, "WhatsApp", ChannelType.WHATSAPP, T0);

    private static Conversation aiConversation() {
        return Conversation.startWithAi(UUID.randomUUID(), CONTACT, CHANNEL, T1);
    }

    private static Conversation humanConversation() {
        Conversation conversation = Conversation.startWaitingForHuman(UUID.randomUUID(), CONTACT, CHANNEL, T1);
        conversation.assignAgent(AGENT_ID, T1);
        return conversation;
    }

    @Test
    void createsInboundMessageFromTheConversationContact() {
        Conversation conversation = aiConversation();
        UUID id = UUID.randomUUID();

        Message message = Message.receivedFromContact(id, conversation, CONTACT, "Oi, tudo bem?", T1, T2);

        assertThat(message.id()).isEqualTo(id);
        assertThat(message.workspaceId()).isEqualTo(WORKSPACE_ID);
        assertThat(message.conversationId()).isEqualTo(conversation.id());
        assertThat(message.direction()).isEqualTo(MessageDirection.INBOUND);
        assertThat(message.authorType()).isEqualTo(MessageAuthorType.CONTACT);
        assertThat(message.authorId()).contains(CONTACT.id());
        assertThat(message.occurredAt()).isEqualTo(T1);
        assertThat(message.recordedAt()).isEqualTo(T2);
    }

    @Test
    void createsAiMessageWithoutInventingAnAuthorId() {
        Message message = Message.producedByAi(UUID.randomUUID(), aiConversation(), "Olá! Como posso ajudar?", T2, T2);

        assertThat(message.direction()).isEqualTo(MessageDirection.OUTBOUND);
        assertThat(message.authorType()).isEqualTo(MessageAuthorType.AI);
        assertThat(message.authorId()).isEmpty();
    }

    @Test
    void createsMessageFromTheAssignedAgent() {
        Message message = Message.producedByAgent(UUID.randomUUID(), humanConversation(), AGENT_ID, "Posso ajudar.",
                T2, T2);

        assertThat(message.direction()).isEqualTo(MessageDirection.OUTBOUND);
        assertThat(message.authorType()).isEqualTo(MessageAuthorType.HUMAN_AGENT);
        assertThat(message.authorId()).contains(AGENT_ID);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "   ", "\n\t" })
    void rejectsBlankContent(String content) {
        assertThatThrownBy(() -> Message.producedByAi(UUID.randomUUID(), aiConversation(), content, T2, T2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("content");
    }

    @Test
    void preservesOriginalContentExactly() {
        String original = "  Olá!\n\nPreciso de um orçamento 🙂  ";

        Message message = Message.receivedFromContact(UUID.randomUUID(), aiConversation(), CONTACT, original, T1, T2);

        assertThat(message.content()).isEqualTo(original);
    }

    @Test
    void rejectsMissingOrNilIdentifiers() {
        Conversation conversation = aiConversation();

        assertThatThrownBy(() -> Message.producedByAi(null, conversation, "x", T2, T2))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("id is required");
        assertThatThrownBy(() -> Message.producedByAi(new UUID(0, 0), conversation, "x", T2, T2))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("id must not be the nil UUID");
        assertThatThrownBy(() -> Message.producedByAi(UUID.randomUUID(), null, "x", T2, T2))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("conversation is required");
        assertThatThrownBy(() -> Message.restore(UUID.randomUUID(), null, conversation.id(), MessageDirection.OUTBOUND,
                MessageAuthorType.AI, null, "x", T2, T2))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("workspaceId is required");
        assertThatThrownBy(() -> Message.restore(UUID.randomUUID(), WORKSPACE_ID, null, MessageDirection.OUTBOUND,
                MessageAuthorType.AI, null, "x", T2, T2))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("conversationId is required");
    }

    @ParameterizedTest
    @CsvSource({ "CONTACT, OUTBOUND", "AI, INBOUND", "HUMAN_AGENT, INBOUND" })
    void rejectsIncompatibleDirectionAndAuthorType(MessageAuthorType authorType, MessageDirection direction) {
        UUID authorId = authorType.requiresAuthorId() ? UUID.randomUUID() : null;

        assertThatThrownBy(() -> Message.restore(UUID.randomUUID(), WORKSPACE_ID, UUID.randomUUID(), direction,
                authorType, authorId, "x", T1, T1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(authorType + " messages must be " + authorType.direction());
    }

    @ParameterizedTest
    @EnumSource(value = MessageAuthorType.class, names = { "CONTACT", "HUMAN_AGENT" })
    void requiresAuthorIdForIdentifiedAuthors(MessageAuthorType authorType) {
        assertThatThrownBy(() -> Message.restore(UUID.randomUUID(), WORKSPACE_ID, UUID.randomUUID(),
                authorType.direction(), authorType, null, "x", T1, T1))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("authorId is required");
    }

    @Test
    void rejectsAuthorIdForAiMessages() {
        assertThatThrownBy(() -> Message.restore(UUID.randomUUID(), WORKSPACE_ID, UUID.randomUUID(),
                MessageDirection.OUTBOUND, MessageAuthorType.AI, UUID.randomUUID(), "x", T1, T1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("authorId must be absent for AI messages");
    }

    @Test
    void rejectsAgentOtherThanTheAssignedOne() {
        assertThatThrownBy(() -> Message.producedByAgent(UUID.randomUUID(), humanConversation(), UUID.randomUUID(),
                "x", T2, T2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("agentId is not the agent assigned to this conversation");
    }

    @Test
    void rejectsContactFromAnotherWorkspace() {
        Contact foreignContact = Contact.create(CONTACT.id(), UUID.randomUUID(), ContactDetails.empty(), T0);

        assertThatThrownBy(() -> Message.receivedFromContact(UUID.randomUUID(), aiConversation(), foreignContact, "x",
                T1, T2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Contact belongs to a different workspace");
    }

    @Test
    void rejectsContactThatIsNotTheConversationParticipant() {
        Contact otherContact = Contact.create(UUID.randomUUID(), WORKSPACE_ID, ContactDetails.empty(), T0);

        assertThatThrownBy(() -> Message.receivedFromContact(UUID.randomUUID(), aiConversation(), otherContact, "x",
                T1, T2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Contact is not the participant of this conversation");
    }

    @Test
    void authorTypeMustMatchConversationState() {
        assertThatThrownBy(() -> Message.producedByAi(UUID.randomUUID(), humanConversation(), "x", T2, T2))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> Message.producedByAgent(UUID.randomUUID(), aiConversation(), AGENT_ID, "x", T2, T2))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsInboundMessageOnClosedConversation() {
        Conversation conversation = aiConversation();
        conversation.close(T2);

        assertThatThrownBy(() -> Message.receivedFromContact(UUID.randomUUID(), conversation, CONTACT, "x", T2, T2))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot add a message to a closed conversation");
    }

    @Test
    void acceptsOutOfOrderAndLateMessages() {
        Conversation conversation = aiConversation();
        Instant oneDayBeforeConversation = T1.minusSeconds(86_400);

        Message late = Message.receivedFromContact(UUID.randomUUID(), conversation, CONTACT, "enviada offline",
                oneDayBeforeConversation, T2);
        Message earlierRecordedLaterOccurred = Message.receivedFromContact(UUID.randomUUID(), conversation, CONTACT,
                "segunda", T2, T2);

        assertThat(late.occurredAt()).isBefore(earlierRecordedLaterOccurred.occurredAt());
        assertThat(late.recordedAt()).isEqualTo(T2);
    }

    @Test
    void toleratesBoundedClockSkewOnly() {
        Conversation conversation = aiConversation();

        Message withinTolerance = Message.receivedFromContact(UUID.randomUUID(), conversation, CONTACT, "x",
                T2.plus(Message.MAX_CLOCK_SKEW), T2);
        assertThat(withinTolerance.occurredAt()).isAfter(withinTolerance.recordedAt());

        assertThatThrownBy(() -> Message.receivedFromContact(UUID.randomUUID(), conversation, CONTACT, "x",
                T2.plus(Message.MAX_CLOCK_SKEW).plusMillis(1), T2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("occurredAt must not be later than recordedAt");
    }

    @Test
    void cannotBeRecordedBeforeTheConversationExisted() {
        assertThatThrownBy(() -> Message.producedByAi(UUID.randomUUID(), aiConversation(), "x", T0, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("recordedAt must not be before conversation createdAt");
    }

    @Test
    void requiresBothInstants() {
        assertThatThrownBy(() -> Message.producedByAi(UUID.randomUUID(), aiConversation(), "x", null, T2))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("occurredAt is required");
        assertThatThrownBy(() -> Message.producedByAi(UUID.randomUUID(), aiConversation(), "x", T2, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("recordedAt is required");
    }

    @Test
    void isImmutable() {
        assertThat(Arrays.stream(Message.class.getDeclaredFields()).filter(f -> !f.isSynthetic()))
                .allMatch(field -> Modifier.isFinal(field.getModifiers()), "all fields are final");
        assertThat(Message.class.getMethods())
                .extracting(m -> m.getName())
                .noneMatch(name -> name.startsWith("set"));
    }

    @Test
    void restoresStoredMessage() {
        UUID conversationId = UUID.randomUUID();
        UUID contactId = UUID.randomUUID();

        Message message = Message.restore(UUID.randomUUID(), WORKSPACE_ID, conversationId, MessageDirection.INBOUND,
                MessageAuthorType.CONTACT, contactId, "x", T0, T1);

        assertThat(message.conversationId()).isEqualTo(conversationId);
        assertThat(message.authorId()).contains(contactId);
    }

    @Test
    void textRepresentationDoesNotExposeContent() {
        Message message = Message.receivedFromContact(UUID.randomUUID(), aiConversation(), CONTACT,
                "Meu CPF é 123.456.789-00", T1, T2);

        assertThat(message.toString()).doesNotContain("CPF", "123.456");
    }
}

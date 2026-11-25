package br.com.eifala.conversation.domain;

import static br.com.eifala.conversation.domain.ConversationStatus.AI_HANDLING;
import static br.com.eifala.conversation.domain.ConversationStatus.CLOSED;
import static br.com.eifala.conversation.domain.ConversationStatus.HUMAN_HANDLING;
import static br.com.eifala.conversation.domain.ConversationStatus.WAITING_FOR_HUMAN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.contact.domain.Contact;
import br.com.eifala.contact.domain.ContactDetails;
import br.com.eifala.integration.domain.Channel;
import br.com.eifala.integration.domain.ChannelType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class ConversationTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID AGENT_A = UUID.randomUUID();
    private static final UUID AGENT_B = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");
    private static final Instant T1 = T0.plusSeconds(60);
    private static final Instant T2 = T1.plusSeconds(60);

    private static final Contact CONTACT = Contact.create(UUID.randomUUID(), WORKSPACE_ID, ContactDetails.empty(), T0);
    private static final Channel CHANNEL =
            Channel.create(UUID.randomUUID(), WORKSPACE_ID, "WhatsApp", ChannelType.WHATSAPP, T0);

    /** Builds a valid conversation in the given status, last updated at T1. */
    private static Conversation conversationIn(ConversationStatus status) {
        UUID agent = status == HUMAN_HANDLING ? AGENT_A : null;
        Instant closedAt = status == CLOSED ? T1 : null;
        return Conversation.restore(UUID.randomUUID(), WORKSPACE_ID, CONTACT.id(), CHANNEL.id(), status, agent, T0,
                T1, closedAt);
    }

    private record Snapshot(ConversationStatus status, Optional<UUID> agent, Instant updatedAt,
            Optional<Instant> closedAt) {

        static Snapshot of(Conversation c) {
            return new Snapshot(c.status(), c.assignedAgentId(), c.updatedAt(), c.closedAt());
        }
    }

    @Nested
    class Start {

        @Test
        void startsInAiHandlingWithIdentityFromContactAndChannel() {
            UUID id = UUID.randomUUID();
            Conversation conversation = Conversation.startWithAi(id, CONTACT, CHANNEL, T0);

            assertThat(conversation.id()).isEqualTo(id);
            assertThat(conversation.workspaceId()).isEqualTo(WORKSPACE_ID);
            assertThat(conversation.contactId()).isEqualTo(CONTACT.id());
            assertThat(conversation.channelId()).isEqualTo(CHANNEL.id());
            assertThat(conversation.status()).isEqualTo(AI_HANDLING);
            assertThat(conversation.isAiHandling()).isTrue();
            assertThat(conversation.isOpen()).isTrue();
            assertThat(conversation.assignedAgentId()).isEmpty();
            assertThat(conversation.closedAt()).isEmpty();
            assertThat(conversation.createdAt()).isEqualTo(T0);
            assertThat(conversation.updatedAt()).isEqualTo(T0);
        }

        @Test
        void startsDirectlyInHumanQueue() {
            Conversation conversation = Conversation.startWaitingForHuman(UUID.randomUUID(), CONTACT, CHANNEL, T0);

            assertThat(conversation.status()).isEqualTo(WAITING_FOR_HUMAN);
            assertThat(conversation.isAiHandling()).isFalse();
            assertThat(conversation.assignedAgentId()).isEmpty();
        }

        @Test
        void rejectsContactAndChannelFromDifferentWorkspaces() {
            Channel foreignChannel =
                    Channel.create(UUID.randomUUID(), UUID.randomUUID(), "Chat", ChannelType.WEB_CHAT, T0);

            assertThatThrownBy(() -> Conversation.startWithAi(UUID.randomUUID(), CONTACT, foreignChannel, T0))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Channel belongs to a different workspace");
        }

        @Test
        void rejectsMissingParticipantsAndIdentifiers() {
            assertThatThrownBy(() -> Conversation.startWithAi(UUID.randomUUID(), null, CHANNEL, T0))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("contact is required");
            assertThatThrownBy(() -> Conversation.startWithAi(UUID.randomUUID(), CONTACT, null, T0))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("channel is required");
            assertThatThrownBy(() -> Conversation.startWithAi(null, CONTACT, CHANNEL, T0))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("id is required");
            assertThatThrownBy(() -> Conversation.startWithAi(UUID.randomUUID(), CONTACT, CHANNEL, null))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("createdAt is required");
        }
    }

    @Nested
    class Transitions {

        @Test
        void requestsHumanFromAi() {
            Conversation conversation = conversationIn(AI_HANDLING);

            conversation.requestHuman(T2);

            assertThat(conversation.status()).isEqualTo(WAITING_FOR_HUMAN);
            assertThat(conversation.assignedAgentId()).isEmpty();
            assertThat(conversation.updatedAt()).isEqualTo(T2);
        }

        @Test
        void assignsAgentFromHumanQueue() {
            Conversation conversation = conversationIn(WAITING_FOR_HUMAN);

            conversation.assignAgent(AGENT_B, T2);

            assertThat(conversation.status()).isEqualTo(HUMAN_HANDLING);
            assertThat(conversation.assignedAgentId()).contains(AGENT_B);
            assertThat(conversation.updatedAt()).isEqualTo(T2);
        }

        @Test
        void transfersBetweenAgents() {
            Conversation conversation = conversationIn(HUMAN_HANDLING);

            conversation.transferTo(AGENT_B, T2);

            assertThat(conversation.status()).isEqualTo(HUMAN_HANDLING);
            assertThat(conversation.assignedAgentId()).contains(AGENT_B);
            assertThat(conversation.updatedAt()).isEqualTo(T2);
        }

        @Test
        void returnsExplicitlyToAiAndClearsAssignment() {
            Conversation conversation = conversationIn(HUMAN_HANDLING);

            conversation.returnToAi(T2);

            assertThat(conversation.status()).isEqualTo(AI_HANDLING);
            assertThat(conversation.assignedAgentId()).isEmpty();
            assertThat(conversation.isAiHandling()).isTrue();
        }

        @Test
        void followsAFullLifecycle() {
            Conversation conversation = Conversation.startWithAi(UUID.randomUUID(), CONTACT, CHANNEL, T0);

            conversation.requestHuman(T0.plusSeconds(1));
            conversation.assignAgent(AGENT_A, T0.plusSeconds(2));
            conversation.transferTo(AGENT_B, T0.plusSeconds(3));
            conversation.returnToAi(T0.plusSeconds(4));
            conversation.requestHuman(T0.plusSeconds(5));
            conversation.close(T0.plusSeconds(6));

            assertThat(conversation.status()).isEqualTo(CLOSED);
            assertThat(conversation.assignedAgentId()).isEmpty();
            assertThat(conversation.closedAt()).contains(T0.plusSeconds(6));
        }

        @ParameterizedTest
        @EnumSource(value = ConversationStatus.class, names = "CLOSED", mode = EnumSource.Mode.EXCLUDE)
        void closesFromEveryOpenStatusAndRecordsClosedAt(ConversationStatus status) {
            Conversation conversation = conversationIn(status);
            Optional<UUID> agentBeforeClosing = conversation.assignedAgentId();

            conversation.close(T2);

            assertThat(conversation.status()).isEqualTo(CLOSED);
            assertThat(conversation.isOpen()).isFalse();
            assertThat(conversation.closedAt()).contains(T2);
            assertThat(conversation.updatedAt()).isEqualTo(T2);
            assertThat(conversation.assignedAgentId())
                    .as("responsible agent is kept as a snapshot when closing")
                    .isEqualTo(agentBeforeClosing);
        }

        @Test
        void acceptsTransitionAtTheSameInstantAsLastUpdate() {
            Conversation conversation = conversationIn(AI_HANDLING);

            conversation.requestHuman(T1);

            assertThat(conversation.updatedAt()).isEqualTo(T1);
        }
    }

    @Nested
    class Rejections {

        static Stream<Arguments> invalidTransitions() {
            Consumer<Conversation> requestHuman = c -> c.requestHuman(T2);
            Consumer<Conversation> assign = c -> c.assignAgent(AGENT_B, T2);
            Consumer<Conversation> transfer = c -> c.transferTo(AGENT_B, T2);
            Consumer<Conversation> returnToAi = c -> c.returnToAi(T2);
            Consumer<Conversation> close = c -> c.close(T2);
            return Stream.of(
                    Arguments.of(AI_HANDLING, "assignAgent", assign),
                    Arguments.of(AI_HANDLING, "transferTo", transfer),
                    Arguments.of(AI_HANDLING, "returnToAi", returnToAi),
                    Arguments.of(WAITING_FOR_HUMAN, "requestHuman", requestHuman),
                    Arguments.of(WAITING_FOR_HUMAN, "transferTo", transfer),
                    Arguments.of(WAITING_FOR_HUMAN, "returnToAi", returnToAi),
                    Arguments.of(HUMAN_HANDLING, "requestHuman", requestHuman),
                    Arguments.of(HUMAN_HANDLING, "assignAgent", assign),
                    Arguments.of(CLOSED, "requestHuman", requestHuman),
                    Arguments.of(CLOSED, "assignAgent", assign),
                    Arguments.of(CLOSED, "transferTo", transfer),
                    Arguments.of(CLOSED, "returnToAi", returnToAi),
                    Arguments.of(CLOSED, "close", close));
        }

        @ParameterizedTest(name = "{0} rejects {1}")
        @MethodSource("invalidTransitions")
        void rejectsInvalidTransitionAndPreservesState(ConversationStatus status, String operation,
                Consumer<Conversation> action) {
            Conversation conversation = conversationIn(status);
            Snapshot before = Snapshot.of(conversation);

            assertThatThrownBy(() -> action.accept(conversation)).isInstanceOf(IllegalStateException.class);

            assertThat(Snapshot.of(conversation)).isEqualTo(before);
        }

        @Test
        void rejectsMissingOrNilAgent() {
            Conversation waiting = conversationIn(WAITING_FOR_HUMAN);
            Conversation human = conversationIn(HUMAN_HANDLING);

            assertThatThrownBy(() -> waiting.assignAgent(null, T2))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("agentId is required");
            assertThatThrownBy(() -> waiting.assignAgent(new UUID(0, 0), T2))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("agentId must not be the nil UUID");
            assertThatThrownBy(() -> human.transferTo(null, T2)).isInstanceOf(IllegalArgumentException.class);

            assertThat(waiting.status()).isEqualTo(WAITING_FOR_HUMAN);
            assertThat(waiting.assignedAgentId()).isEmpty();
            assertThat(human.assignedAgentId()).contains(AGENT_A);
        }

        @Test
        void rejectsTransferToTheAlreadyAssignedAgent() {
            Conversation conversation = conversationIn(HUMAN_HANDLING);
            Snapshot before = Snapshot.of(conversation);

            assertThatThrownBy(() -> conversation.transferTo(AGENT_A, T2))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(Snapshot.of(conversation)).isEqualTo(before);
        }

        @Test
        void rejectsTransitionBeforeLastUpdateAndPreservesState() {
            Conversation conversation = conversationIn(AI_HANDLING);
            Snapshot before = Snapshot.of(conversation);

            assertThatThrownBy(() -> conversation.close(T1.minusMillis(1)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("at must not be before updatedAt");
            assertThat(Snapshot.of(conversation)).isEqualTo(before);
        }
    }

    @Nested
    class AiEligibility {

        @ParameterizedTest
        @EnumSource(ConversationStatus.class)
        void onlyAiHandlingIsEligibleForAutomatedHandling(ConversationStatus status) {
            assertThat(conversationIn(status).isAiHandling()).isEqualTo(status == AI_HANDLING);
        }
    }

    @Nested
    class RestoredStateInvariants {

        private final UUID id = UUID.randomUUID();

        @Test
        void humanHandlingRequiresAnAgent() {
            assertThatThrownBy(() -> Conversation.restore(id, WORKSPACE_ID, CONTACT.id(), CHANNEL.id(),
                    HUMAN_HANDLING, null, T0, T1, null))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("assignedAgentId is required");
        }

        @ParameterizedTest
        @EnumSource(value = ConversationStatus.class, names = { "AI_HANDLING", "WAITING_FOR_HUMAN" })
        void nonHumanOpenStatusesHaveNoAgent(ConversationStatus status) {
            assertThatThrownBy(() -> Conversation.restore(id, WORKSPACE_ID, CONTACT.id(), CHANNEL.id(), status,
                    AGENT_A, T0, T1, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageStartingWith("assignedAgentId must be absent");
        }

        @Test
        void openConversationHasNoClosedAt() {
            assertThatThrownBy(() -> Conversation.restore(id, WORKSPACE_ID, CONTACT.id(), CHANNEL.id(), AI_HANDLING,
                    null, T0, T1, T1))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("closedAt must be absent for an open conversation");
        }

        @Test
        void closedConversationRequiresConsistentClosedAt() {
            assertThatThrownBy(() -> Conversation.restore(id, WORKSPACE_ID, CONTACT.id(), CHANNEL.id(), CLOSED, null,
                    T0, T1, null))
                    .isInstanceOf(IllegalArgumentException.class).hasMessage("closedAt is required");
            assertThatThrownBy(() -> Conversation.restore(id, WORKSPACE_ID, CONTACT.id(), CHANNEL.id(), CLOSED, null,
                    T1, T2, T0))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("closedAt must not be before createdAt");
            assertThatThrownBy(() -> Conversation.restore(id, WORKSPACE_ID, CONTACT.id(), CHANNEL.id(), CLOSED, null,
                    T0, T1, T2))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("updatedAt must not be before closedAt");
        }

        @Test
        void requiresAllIdentityAssociations() {
            assertThatThrownBy(() -> Conversation.restore(id, null, CONTACT.id(), CHANNEL.id(), AI_HANDLING, null,
                    T0, T0, null)).hasMessage("workspaceId is required");
            assertThatThrownBy(() -> Conversation.restore(id, WORKSPACE_ID, null, CHANNEL.id(), AI_HANDLING, null,
                    T0, T0, null)).hasMessage("contactId is required");
            assertThatThrownBy(() -> Conversation.restore(id, WORKSPACE_ID, CONTACT.id(), null, AI_HANDLING, null,
                    T0, T0, null)).hasMessage("channelId is required");
            assertThatThrownBy(() -> Conversation.restore(id, WORKSPACE_ID, CONTACT.id(), CHANNEL.id(), null, null,
                    T0, T0, null)).hasMessage("status is required");
        }
    }
}

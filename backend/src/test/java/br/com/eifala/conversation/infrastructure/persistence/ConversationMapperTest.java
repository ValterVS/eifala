package br.com.eifala.conversation.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.eifala.conversation.domain.Conversation;
import br.com.eifala.conversation.domain.ConversationStatus;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ConversationMapperTest {

    private static final Instant CREATED = Instant.parse("2026-01-10T12:00:00.000000500Z");
    private static final Instant UPDATED = Instant.parse("2026-01-10T13:00:00.123456789Z");

    private static Conversation inStatus(ConversationStatus status, UUID agent) {
        Instant closedAt = status == ConversationStatus.CLOSED ? UPDATED : null;
        return Conversation.restore(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                status, agent, CREATED, UPDATED, closedAt);
    }

    @ParameterizedTest
    @EnumSource(ConversationStatus.class)
    void roundTripPreservesEveryStatus(ConversationStatus status) {
        UUID agent = status == ConversationStatus.HUMAN_HANDLING ? UUID.randomUUID() : null;
        Conversation original = inStatus(status, agent);

        Conversation restored = ConversationMapper.toDomain(ConversationMapper.toEntity(original));

        assertThat(restored.id()).isEqualTo(original.id());
        assertThat(restored.workspaceId()).isEqualTo(original.workspaceId());
        assertThat(restored.contactId()).isEqualTo(original.contactId());
        assertThat(restored.channelId()).isEqualTo(original.channelId());
        assertThat(restored.status()).isEqualTo(status);
        assertThat(restored.assignedAgentId()).isEqualTo(original.assignedAgentId());
        assertThat(restored.createdAt()).isEqualTo(Instant.parse("2026-01-10T12:00:00Z"));
        assertThat(restored.updatedAt()).isEqualTo(Instant.parse("2026-01-10T13:00:00.123456Z"));
        assertThat(restored.closedAt()).isEqualTo(original.closedAt().map(i -> Instant.parse("2026-01-10T13:00:00.123456Z")));
    }

    @Test
    void closedConversationKeepsLastResponsibleAgent() {
        UUID agent = UUID.randomUUID();
        Conversation original = inStatus(ConversationStatus.CLOSED, agent);

        Conversation restored = ConversationMapper.toDomain(ConversationMapper.toEntity(original));

        assertThat(restored.isClosed()).isTrue();
        assertThat(restored.assignedAgentId()).contains(agent);
        assertThat(restored.closedAt()).isPresent();
    }

    @Test
    void newEntityHasNoVersionUntilPersisted() {
        assertThat(ConversationMapper.toEntity(inStatus(ConversationStatus.AI_HANDLING, null)).getVersion()).isNull();
    }
}

package br.com.eifala.messaging.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.eifala.messaging.domain.Message;
import br.com.eifala.messaging.domain.MessageAuthorType;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MessageMapperTest {

    private static final Instant OCCURRED = Instant.parse("2026-01-10T11:59:59.987654321Z");
    private static final Instant RECORDED = Instant.parse("2026-01-10T12:00:00.000000001Z");
    private static final String CONTENT = "  Olá!\n\nPreciso de um orçamento 🙂\t ";

    @ParameterizedTest
    @EnumSource(MessageAuthorType.class)
    void roundTripPreservesEveryAttributeForEachAuthorType(MessageAuthorType authorType) {
        UUID authorId = authorType.requiresAuthorId() ? UUID.randomUUID() : null;
        Message original = Message.restore(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                authorType.direction(), authorType, authorId, CONTENT, OCCURRED, RECORDED);

        Message restored = MessageMapper.toDomain(MessageMapper.toEntity(original));

        assertThat(restored.id()).isEqualTo(original.id());
        assertThat(restored.workspaceId()).isEqualTo(original.workspaceId());
        assertThat(restored.conversationId()).isEqualTo(original.conversationId());
        assertThat(restored.direction()).isEqualTo(authorType.direction());
        assertThat(restored.authorType()).isEqualTo(authorType);
        assertThat(restored.authorId()).isEqualTo(original.authorId());
        assertThat(restored.content()).isEqualTo(CONTENT);
        assertThat(restored.occurredAt()).isEqualTo(Instant.parse("2026-01-10T11:59:59.987654Z"));
        assertThat(restored.recordedAt()).isEqualTo(Instant.parse("2026-01-10T12:00:00Z"));
    }
}

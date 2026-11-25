package br.com.eifala.integration.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.eifala.integration.domain.Channel;
import br.com.eifala.integration.domain.ChannelStatus;
import br.com.eifala.integration.domain.ChannelType;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ChannelMapperTest {

    private static final Instant CREATED = Instant.parse("2026-01-10T12:00:00.999999999Z");
    private static final Instant UPDATED = Instant.parse("2026-01-12T12:00:00Z");

    @ParameterizedTest
    @EnumSource(ChannelType.class)
    void roundTripPreservesEveryAttribute(ChannelType type) {
        Channel original = Channel.restore(UUID.randomUUID(), UUID.randomUUID(), "Atendimento", type,
                ChannelStatus.INACTIVE, CREATED, UPDATED);

        Channel restored = ChannelMapper.toDomain(ChannelMapper.toEntity(original));

        assertThat(restored.id()).isEqualTo(original.id());
        assertThat(restored.workspaceId()).isEqualTo(original.workspaceId());
        assertThat(restored.name()).isEqualTo("Atendimento");
        assertThat(restored.type()).isEqualTo(type);
        assertThat(restored.status()).isEqualTo(ChannelStatus.INACTIVE);
        assertThat(restored.createdAt()).isEqualTo(Instant.parse("2026-01-10T12:00:00.999999Z"));
        assertThat(restored.updatedAt()).isEqualTo(UPDATED);
    }
}

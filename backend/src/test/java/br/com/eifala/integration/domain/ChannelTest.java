package br.com.eifala.integration.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ChannelTest {

    private static final UUID ID = UUID.randomUUID();
    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");
    private static final Instant T1 = T0.plusSeconds(60);

    private static Channel whatsapp() {
        return Channel.create(ID, WORKSPACE_ID, "WhatsApp Comercial", ChannelType.WHATSAPP, T0);
    }

    @ParameterizedTest
    @EnumSource(ChannelType.class)
    void createsActiveChannelOfEverySupportedType(ChannelType type) {
        Channel channel = Channel.create(ID, WORKSPACE_ID, " Atendimento ", type, T0);

        assertThat(channel.id()).isEqualTo(ID);
        assertThat(channel.workspaceId()).isEqualTo(WORKSPACE_ID);
        assertThat(channel.name()).isEqualTo("Atendimento");
        assertThat(channel.type()).isEqualTo(type);
        assertThat(channel.status()).isEqualTo(ChannelStatus.ACTIVE);
        assertThat(channel.isActive()).isTrue();
        assertThat(channel.createdAt()).isEqualTo(T0);
        assertThat(channel.updatedAt()).isEqualTo(T0);
    }

    @Test
    void supportsExactlyTheInitialChannelTypes() {
        assertThat(ChannelType.values())
                .containsExactly(ChannelType.WHATSAPP, ChannelType.WEB_CHAT, ChannelType.EMAIL);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "  " })
    void rejectsInvalidName(String name) {
        assertThatThrownBy(() -> Channel.create(ID, WORKSPACE_ID, name, ChannelType.WHATSAPP, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("name");
    }

    @Test
    void rejectsMissingRequiredValues() {
        assertThatThrownBy(() -> Channel.create(null, WORKSPACE_ID, "Chat", ChannelType.WEB_CHAT, T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("id is required");
        assertThatThrownBy(() -> Channel.create(ID, null, "Chat", ChannelType.WEB_CHAT, T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("workspaceId is required");
        assertThatThrownBy(() -> Channel.create(ID, new UUID(0, 0), "Chat", ChannelType.WEB_CHAT, T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("workspaceId must not be the nil UUID");
        assertThatThrownBy(() -> Channel.create(ID, WORKSPACE_ID, "Chat", null, T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("type is required");
        assertThatThrownBy(() -> Channel.restore(ID, WORKSPACE_ID, "Chat", ChannelType.WEB_CHAT, null, T0, T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("status is required");
    }

    @Test
    void deactivatesAndActivates() {
        Channel channel = whatsapp();

        channel.deactivate(T1);
        assertThat(channel.status()).isEqualTo(ChannelStatus.INACTIVE);
        assertThat(channel.updatedAt()).isEqualTo(T1);

        Instant t2 = T1.plusSeconds(1);
        channel.activate(t2);
        assertThat(channel.status()).isEqualTo(ChannelStatus.ACTIVE);
        assertThat(channel.updatedAt()).isEqualTo(t2);
    }

    @Test
    void rejectsRepeatedStatusTransitionsWithoutChangingState() {
        Channel channel = whatsapp();

        assertThatThrownBy(() -> channel.activate(T1)).isInstanceOf(IllegalStateException.class);
        assertThat(channel.status()).isEqualTo(ChannelStatus.ACTIVE);
        assertThat(channel.updatedAt()).isEqualTo(T0);
    }

    @Test
    void renamesButKeepsTypeAndWorkspace() {
        Channel channel = whatsapp();

        channel.rename("WhatsApp Suporte", T1);

        assertThat(channel.name()).isEqualTo("WhatsApp Suporte");
        assertThat(channel.type()).isEqualTo(ChannelType.WHATSAPP);
        assertThat(channel.workspaceId()).isEqualTo(WORKSPACE_ID);
        assertThat(channel.updatedAt()).isEqualTo(T1);
    }

    @Test
    void invalidRenameLeavesChannelUnchanged() {
        Channel channel = whatsapp();

        assertThatThrownBy(() -> channel.rename("", T1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> channel.rename("Novo", T0.minusMillis(1))).isInstanceOf(IllegalArgumentException.class);

        assertThat(channel.name()).isEqualTo("WhatsApp Comercial");
        assertThat(channel.updatedAt()).isEqualTo(T0);
    }

    @Test
    void rejectsInconsistentStoredDates() {
        assertThatThrownBy(() -> Channel.restore(ID, WORKSPACE_ID, "Chat", ChannelType.WEB_CHAT,
                ChannelStatus.ACTIVE, T1, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("updatedAt must not be before createdAt");
    }
}

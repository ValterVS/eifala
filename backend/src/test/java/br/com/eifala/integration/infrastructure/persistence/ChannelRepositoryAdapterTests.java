package br.com.eifala.integration.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.PersistenceIntegrationTest;
import br.com.eifala.integration.application.port.ChannelRepository;
import br.com.eifala.integration.domain.Channel;
import br.com.eifala.integration.domain.ChannelStatus;
import br.com.eifala.integration.domain.ChannelType;
import br.com.eifala.shared.application.AggregateNotFoundException;
import br.com.eifala.shared.application.PageQuery;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.Workspace;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@PersistenceIntegrationTest
class ChannelRepositoryAdapterTests {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");

    @Autowired
    private ChannelRepository repository;

    @Autowired
    private WorkspaceRepository workspaces;

    @Autowired
    private JdbcTemplate jdbc;

    private UUID workspaceA;
    private UUID workspaceB;

    @BeforeEach
    void createWorkspaces() {
        workspaceA = UUID.randomUUID();
        workspaceB = UUID.randomUUID();
        workspaces.create(Workspace.create(workspaceA, "A", T0));
        workspaces.create(Workspace.create(workspaceB, "B", T0));
    }

    private Channel newChannel(UUID workspaceId, ChannelType type) {
        Channel channel = Channel.create(UUID.randomUUID(), workspaceId, "WhatsApp Comercial", type, T0);
        repository.create(channel);
        return channel;
    }

    @Test
    void persistsAndRetrievesChannel() {
        Channel channel = newChannel(workspaceA, ChannelType.WHATSAPP);

        Channel found = repository.findByWorkspaceIdAndId(workspaceA, channel.id()).orElseThrow();

        assertThat(found.name()).isEqualTo("WhatsApp Comercial");
        assertThat(found.type()).isEqualTo(ChannelType.WHATSAPP);
        assertThat(found.status()).isEqualTo(ChannelStatus.ACTIVE);
        assertThat(found.workspaceId()).isEqualTo(workspaceA);
    }

    @Test
    void changesStatusAndName() {
        Channel channel = newChannel(workspaceA, ChannelType.EMAIL);

        channel.deactivate(T0.plusSeconds(1));
        channel.rename("E-mail Suporte", T0.plusSeconds(2));
        repository.update(channel);

        Channel found = repository.findByWorkspaceIdAndId(workspaceA, channel.id()).orElseThrow();
        assertThat(found.status()).isEqualTo(ChannelStatus.INACTIVE);
        assertThat(found.name()).isEqualTo("E-mail Suporte");
        assertThat(found.type()).isEqualTo(ChannelType.EMAIL);
        assertThat(found.updatedAt()).isEqualTo(T0.plusSeconds(2));
    }

    @Test
    void queriesAreIsolatedByWorkspace() {
        Channel channelA = newChannel(workspaceA, ChannelType.WHATSAPP);
        Channel channelB = newChannel(workspaceB, ChannelType.WEB_CHAT);

        assertThat(repository.findByWorkspaceId(workspaceA, PageQuery.first(10)))
                .extracting(Channel::id).containsExactly(channelA.id());
        assertThat(repository.findByWorkspaceIdAndId(workspaceA, channelB.id())).isEmpty();
        assertThat(repository.findByWorkspaceIdAndId(workspaceB, channelA.id())).isEmpty();
    }

    @Test
    void updateWithConflictingWorkspaceFails() {
        Channel channel = newChannel(workspaceA, ChannelType.WHATSAPP);
        Channel moved = Channel.restore(channel.id(), workspaceB, "Hijacked", ChannelType.WHATSAPP,
                ChannelStatus.ACTIVE, T0, T0.plusSeconds(1));

        assertThatThrownBy(() -> repository.update(moved)).isInstanceOf(AggregateNotFoundException.class);
        assertThat(repository.findByWorkspaceIdAndId(workspaceA, channel.id()).orElseThrow().name())
                .isEqualTo("WhatsApp Comercial");
    }

    @Test
    void databaseRejectsInvalidType() {
        assertThatThrownBy(() -> jdbc.update("insert into channels (id, workspace_id, name, type, status, created_at,"
                + " updated_at) values (?, ?, 'SMS', 'SMS', 'ACTIVE', now(), now())", UUID.randomUUID(), workspaceA))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_channels_type");
    }

    @Test
    void databaseRejectsInvalidStatus() {
        assertThatThrownBy(() -> jdbc.update("insert into channels (id, workspace_id, name, type, status, created_at,"
                + " updated_at) values (?, ?, 'X', 'EMAIL', 'CONNECTED', now(), now())", UUID.randomUUID(), workspaceA))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_channels_status");
    }
}

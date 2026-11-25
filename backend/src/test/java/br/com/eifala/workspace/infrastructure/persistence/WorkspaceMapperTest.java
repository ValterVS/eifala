package br.com.eifala.workspace.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.eifala.workspace.domain.Workspace;
import br.com.eifala.workspace.domain.WorkspaceStatus;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WorkspaceMapperTest {

    private static final Instant CREATED = Instant.parse("2026-01-10T12:00:00.123456789Z");
    private static final Instant UPDATED = Instant.parse("2026-01-11T08:30:00.000001999Z");

    @Test
    void roundTripPreservesEveryAttributeAtMicrosecondPrecision() {
        UUID id = UUID.randomUUID();
        Workspace original = Workspace.restore(id, "Clínica Bem Viver", WorkspaceStatus.INACTIVE, CREATED, UPDATED);

        Workspace restored = WorkspaceMapper.toDomain(WorkspaceMapper.toEntity(original));

        assertThat(restored.id()).isEqualTo(id);
        assertThat(restored.name()).isEqualTo("Clínica Bem Viver");
        assertThat(restored.status()).isEqualTo(WorkspaceStatus.INACTIVE);
        assertThat(restored.createdAt()).isEqualTo(Instant.parse("2026-01-10T12:00:00.123456Z"));
        assertThat(restored.updatedAt()).isEqualTo(Instant.parse("2026-01-11T08:30:00.000001Z"));
    }

    @Test
    void copiesOnlyMutableState() {
        Workspace workspace = Workspace.create(UUID.randomUUID(), "Acme", CREATED);
        WorkspaceJpaEntity entity = WorkspaceMapper.toEntity(workspace);

        workspace.rename("Acme Serviços", UPDATED);
        workspace.deactivate(UPDATED);
        WorkspaceMapper.copyMutableState(workspace, entity);

        assertThat(entity.getId()).isEqualTo(workspace.id());
        assertThat(entity.getName()).isEqualTo("Acme Serviços");
        assertThat(entity.getStatus()).isEqualTo(WorkspaceStatus.INACTIVE);
        assertThat(entity.getCreatedAt()).isEqualTo(Instant.parse("2026-01-10T12:00:00.123456Z"));
        assertThat(entity.getUpdatedAt()).isEqualTo(Instant.parse("2026-01-11T08:30:00.000001Z"));
    }
}

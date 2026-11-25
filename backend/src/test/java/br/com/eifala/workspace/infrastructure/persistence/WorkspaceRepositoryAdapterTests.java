package br.com.eifala.workspace.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.PersistenceIntegrationTest;
import br.com.eifala.shared.application.AggregateNotFoundException;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.Workspace;
import br.com.eifala.workspace.domain.WorkspaceStatus;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@PersistenceIntegrationTest
class WorkspaceRepositoryAdapterTests {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00.123456789Z");

    @Autowired
    private WorkspaceRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void persistsAndRetrievesWorkspace() {
        Workspace workspace = Workspace.create(UUID.randomUUID(), "Oficina do Zé", T0);

        repository.create(workspace);

        Workspace found = repository.findById(workspace.id()).orElseThrow();
        assertThat(found.id()).isEqualTo(workspace.id());
        assertThat(found.name()).isEqualTo("Oficina do Zé");
        assertThat(found.status()).isEqualTo(WorkspaceStatus.ACTIVE);
        assertThat(found.createdAt()).isEqualTo(Instant.parse("2026-01-10T12:00:00.123456Z"));
    }

    @Test
    void returnsEmptyForUnknownId() {
        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void updatesNameAndStatus() {
        Workspace workspace = Workspace.create(UUID.randomUUID(), "Acme", T0);
        repository.create(workspace);

        workspace.rename("Acme Serviços", T0.plusSeconds(10));
        workspace.deactivate(T0.plusSeconds(20));
        repository.update(workspace);

        Workspace found = repository.findById(workspace.id()).orElseThrow();
        assertThat(found.name()).isEqualTo("Acme Serviços");
        assertThat(found.status()).isEqualTo(WorkspaceStatus.INACTIVE);
        assertThat(found.updatedAt()).isEqualTo(Instant.parse("2026-01-10T12:00:20.123456Z"));
        assertThat(found.createdAt()).isEqualTo(Instant.parse("2026-01-10T12:00:00.123456Z"));
    }

    @Test
    void createWithExistingIdFailsWithoutOverwriting() {
        UUID id = UUID.randomUUID();
        repository.create(Workspace.create(id, "Original", T0));

        assertThatThrownBy(() -> repository.create(Workspace.create(id, "Impostor", T0)))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(repository.findById(id).orElseThrow().name()).isEqualTo("Original");
    }

    @Test
    void updateOfUnknownWorkspaceFails() {
        assertThatThrownBy(() -> repository.update(Workspace.create(UUID.randomUUID(), "Ghost", T0)))
                .isInstanceOf(AggregateNotFoundException.class);
    }

    @Test
    void databaseRejectsInvalidStatus() {
        assertThatThrownBy(() -> jdbc.update(
                "insert into workspaces (id, name, status, created_at, updated_at) values (?, 'X', 'SUSPENDED', now(), now())",
                UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_workspaces_status");
    }

    @Test
    void databaseRejectsUpdatedAtBeforeCreatedAt() {
        Timestamp created = Timestamp.from(T0);
        Timestamp updated = Timestamp.from(T0.minusSeconds(1));

        assertThatThrownBy(() -> jdbc.update(
                "insert into workspaces (id, name, status, created_at, updated_at) values (?, 'X', 'ACTIVE', ?, ?)",
                UUID.randomUUID(), created, updated))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_workspaces_updated_after_created");
    }

    @Test
    void databaseRejectsBlankName() {
        assertThatThrownBy(() -> jdbc.update(
                "insert into workspaces (id, name, status, created_at, updated_at) values (?, ' \t ', 'ACTIVE', now(), now())",
                UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_workspaces_name_not_blank");
    }
}

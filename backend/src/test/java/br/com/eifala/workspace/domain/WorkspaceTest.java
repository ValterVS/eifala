package br.com.eifala.workspace.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class WorkspaceTest {

    private static final UUID ID = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");
    private static final Instant T1 = T0.plusSeconds(60);

    @Test
    void createsActiveWorkspaceWithStrippedName() {
        Workspace workspace = Workspace.create(ID, "  Clínica Bem Viver  ", T0);

        assertThat(workspace.id()).isEqualTo(ID);
        assertThat(workspace.name()).isEqualTo("Clínica Bem Viver");
        assertThat(workspace.status()).isEqualTo(WorkspaceStatus.ACTIVE);
        assertThat(workspace.isActive()).isTrue();
        assertThat(workspace.createdAt()).isEqualTo(T0);
        assertThat(workspace.updatedAt()).isEqualTo(T0);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "   ", "\t\n" })
    void rejectsInvalidName(String name) {
        assertThatThrownBy(() -> Workspace.create(ID, name, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("name");
    }

    @Test
    void rejectsMissingOrNilId() {
        assertThatThrownBy(() -> Workspace.create(null, "Acme", T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("id is required");
        assertThatThrownBy(() -> Workspace.create(new UUID(0, 0), "Acme", T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("id must not be the nil UUID");
    }

    @Test
    void rejectsMissingCreationInstant() {
        assertThatThrownBy(() -> Workspace.create(ID, "Acme", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("createdAt is required");
    }

    @Test
    void renamesAndTouchesUpdatedAt() {
        Workspace workspace = Workspace.create(ID, "Acme", T0);

        workspace.rename("Acme Serviços", T1);

        assertThat(workspace.name()).isEqualTo("Acme Serviços");
        assertThat(workspace.updatedAt()).isEqualTo(T1);
        assertThat(workspace.createdAt()).isEqualTo(T0);
    }

    @Test
    void invalidRenameLeavesWorkspaceUnchanged() {
        Workspace workspace = Workspace.create(ID, "Acme", T0);

        assertThatThrownBy(() -> workspace.rename(" ", T1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> workspace.rename("Other", T0.minusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("at must not be before updatedAt");

        assertThat(workspace.name()).isEqualTo("Acme");
        assertThat(workspace.updatedAt()).isEqualTo(T0);
    }

    @Test
    void deactivatesAndReactivates() {
        Workspace workspace = Workspace.create(ID, "Acme", T0);

        workspace.deactivate(T1);
        assertThat(workspace.status()).isEqualTo(WorkspaceStatus.INACTIVE);
        assertThat(workspace.isActive()).isFalse();
        assertThat(workspace.updatedAt()).isEqualTo(T1);

        Instant t2 = T1.plusSeconds(60);
        workspace.reactivate(t2);
        assertThat(workspace.status()).isEqualTo(WorkspaceStatus.ACTIVE);
        assertThat(workspace.updatedAt()).isEqualTo(t2);
    }

    @Test
    void rejectsRepeatedTransitionsWithoutChangingState() {
        Workspace workspace = Workspace.create(ID, "Acme", T0);

        assertThatThrownBy(() -> workspace.reactivate(T1)).isInstanceOf(IllegalStateException.class);
        assertThat(workspace.status()).isEqualTo(WorkspaceStatus.ACTIVE);
        assertThat(workspace.updatedAt()).isEqualTo(T0);

        workspace.deactivate(T1);
        assertThatThrownBy(() -> workspace.deactivate(T1.plusSeconds(1))).isInstanceOf(IllegalStateException.class);
        assertThat(workspace.status()).isEqualTo(WorkspaceStatus.INACTIVE);
        assertThat(workspace.updatedAt()).isEqualTo(T1);
    }

    @Test
    void rejectsInconsistentStoredDates() {
        assertThatThrownBy(() -> Workspace.restore(ID, "Acme", WorkspaceStatus.ACTIVE, T1, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("updatedAt must not be before createdAt");
    }

    @Test
    void restoresValidState() {
        Workspace workspace = Workspace.restore(ID, "Acme", WorkspaceStatus.INACTIVE, T0, T1);

        assertThat(workspace.status()).isEqualTo(WorkspaceStatus.INACTIVE);
        assertThat(workspace.updatedAt()).isEqualTo(T1);
    }

    @Test
    void equalityIsBasedOnIdentity() {
        Workspace a = Workspace.create(ID, "Acme", T0);
        Workspace b = Workspace.restore(ID, "Renamed", WorkspaceStatus.INACTIVE, T0, T1);

        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
        assertThat(a).isNotEqualTo(Workspace.create(UUID.randomUUID(), "Acme", T0));
    }
}

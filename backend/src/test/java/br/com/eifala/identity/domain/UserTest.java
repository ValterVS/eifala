package br.com.eifala.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class UserTest {

    private static final UUID ID = UUID.randomUUID();
    private static final EmailAddress EMAIL = EmailAddress.of("ana@empresa.com.br");
    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");
    private static final Instant T1 = T0.plusSeconds(60);

    @Test
    void createsActiveUser() {
        User user = User.create(ID, EMAIL, "  Ana Souza ", T0);

        assertThat(user.id()).isEqualTo(ID);
        assertThat(user.email()).isEqualTo(EMAIL);
        assertThat(user.displayName()).isEqualTo("Ana Souza");
        assertThat(user.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.isActive()).isTrue();
        assertThat(user.createdAt()).isEqualTo(T0);
        assertThat(user.updatedAt()).isEqualTo(T0);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "   ", "\t" })
    void rejectsMissingDisplayName(String displayName) {
        assertThatThrownBy(() -> User.create(ID, EMAIL, displayName, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("displayName");
    }

    @Test
    void limitsDisplayNameByCodePoints() {
        String emoji = "😀"; // one code point, two UTF-16 units
        assertThat(User.create(ID, EMAIL, emoji.repeat(100), T0).displayName()).hasSize(200);
        assertThatThrownBy(() -> User.create(ID, EMAIL, "a".repeat(101), T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("displayName must have at most 100 characters");
    }

    @Test
    void rejectsMissingIdentifiersAndInstants() {
        assertThatThrownBy(() -> User.create(null, EMAIL, "Ana", T0)).hasMessage("id is required");
        assertThatThrownBy(() -> User.create(new UUID(0, 0), EMAIL, "Ana", T0))
                .hasMessage("id must not be the nil UUID");
        assertThatThrownBy(() -> User.create(ID, null, "Ana", T0)).hasMessage("email is required");
        assertThatThrownBy(() -> User.create(ID, EMAIL, "Ana", null)).hasMessage("createdAt is required");
        assertThatThrownBy(() -> User.restore(ID, EMAIL, "Ana", UserStatus.ACTIVE, T1, T0))
                .hasMessage("updatedAt must not be before createdAt");
    }

    @Test
    void deactivatesAndReactivatesWithControlledTransitions() {
        User user = User.create(ID, EMAIL, "Ana", T0);

        user.deactivate(T1);

        assertThat(user.isActive()).isFalse();
        assertThat(user.updatedAt()).isEqualTo(T1);
        assertThatThrownBy(() -> user.deactivate(T1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("User must be ACTIVE to become INACTIVE");

        user.reactivate(T1.plusSeconds(1));
        assertThat(user.isActive()).isTrue();
        assertThatThrownBy(() -> user.reactivate(T1.plusSeconds(2))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsTransitionsBackInTimeWithoutChangingState() {
        User user = User.create(ID, EMAIL, "Ana", T1);

        assertThatThrownBy(() -> user.deactivate(T0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> user.rename("Outra", T0)).isInstanceOf(IllegalArgumentException.class);

        assertThat(user.isActive()).isTrue();
        assertThat(user.displayName()).isEqualTo("Ana");
    }

    @Test
    void restoreValidatesStoredState() {
        User user = User.restore(ID, EMAIL, "Ana", UserStatus.INACTIVE, T0, T1);

        assertThat(user.status()).isEqualTo(UserStatus.INACTIVE);
        assertThatThrownBy(() -> User.restore(ID, EMAIL, "Ana", null, T0, T1)).hasMessage("status is required");
    }

    @Test
    void neverExposesPersonalDataInToString() {
        User user = User.create(ID, EMAIL, "Ana Souza", T0);

        assertThat(user.toString()).contains(ID.toString()).doesNotContain("ana@", "Ana Souza");
        assertThat(EMAIL.toString()).doesNotContain("ana");
    }

    @Test
    void equalityIsBasedOnIdentifier() {
        assertThat(User.create(ID, EMAIL, "Ana", T0))
                .isEqualTo(User.restore(ID, EmailAddress.of("outra@empresa.com"), "Outra", UserStatus.INACTIVE, T0, T1));
    }
}

package br.com.eifala.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class DomainChecksTest {

    private static final String WITH_NUL = "Cliente" + (char) 0 + "VIP";

    @Test
    void requiredTextRejectsTheNulCharacterBecausePostgresqlCannotStoreIt() {
        assertThatThrownBy(() -> DomainChecks.requireText(WITH_NUL, "name"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("name must not contain the NUL character");
        assertThatThrownBy(() -> DomainChecks.requireNonBlank(WITH_NUL, "content"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("content must not contain the NUL character");
    }

    @Test
    void optionalTextRejectsTheNulCharacter() {
        assertThatThrownBy(() -> DomainChecks.optionalText(WITH_NUL, "displayName"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("displayName must not contain the NUL character")
                .hasMessageNotContaining("Cliente");
    }

    @Test
    void otherControlAndNonAsciiCharactersRemainAccepted() {
        assertThat(DomainChecks.requireText(" Olá\tmundo ", "name")).isEqualTo("Olá\tmundo");
        assertThat(DomainChecks.optionalText("  ", "displayName")).isNull();
    }
}

package br.com.eifala.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EmailAddressTest {

    @Test
    void normalizesSurroundingWhitespaceAndCase() {
        assertThat(EmailAddress.of("  Ana.Souza+Vendas@Empresa.COM.br \n").value())
                .isEqualTo("ana.souza+vendas@empresa.com.br");
    }

    @Test
    void differentlyCasedAddressesAreEqual() {
        assertThat(EmailAddress.of("ANA@EMPRESA.COM")).isEqualTo(EmailAddress.of("ana@empresa.com"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "   ", "ana", "@empresa.com", "ana@", "ana@@empresa.com", "ana@emp@resa.com",
            "ana souza@empresa.com", "joão@empresa.com", "ana@empresa.com\u0000" })
    void rejectsInvalidAddressesWithoutEchoingThem(String value) {
        assertThatThrownBy(() -> EmailAddress.of(value))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("email has an invalid format");
    }

    @Test
    void rejectsNull() {
        assertThatThrownBy(() -> EmailAddress.of(null)).hasMessage("email is required");
    }

    @Test
    void acceptsUpTo254Characters() {
        String local = "a".repeat(64);
        String domain = "d".repeat(254 - 65);
        assertThat(EmailAddress.of(local + "@" + domain).value()).hasSize(254);
        assertThatThrownBy(() -> EmailAddress.of(local + "@" + domain + "x"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

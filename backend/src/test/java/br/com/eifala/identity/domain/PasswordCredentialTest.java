package br.com.eifala.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PasswordCredentialTest {

    private static final UUID USER = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");

    @Test
    void requiresAnEncodedHashThatNamesItsAlgorithm() {
        assertThat(PasswordCredential.create(USER, "{argon2}$argon2id$v=19$...", T0).passwordHash())
                .startsWith("{argon2}");
        assertThatThrownBy(() -> PasswordCredential.create(USER, "senha-em-texto", T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("passwordHash must name its encoding algorithm");
        assertThatThrownBy(() -> PasswordCredential.create(USER, " ", T0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void neverPrintsTheHash() {
        PasswordCredential credential = PasswordCredential.create(USER, "{argon2}$argon2id$segredo", T0);

        assertThat(credential.toString()).contains(USER.toString()).doesNotContain("argon2", "segredo");
    }
}

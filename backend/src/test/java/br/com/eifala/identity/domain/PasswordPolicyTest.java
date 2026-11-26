package br.com.eifala.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    @Test
    void acceptsLongPassphrasesWithoutCompositionRules() {
        assertThat(PasswordPolicy.requireAcceptable("cavalo correto bateria grampo"))
                .isEqualTo("cavalo correto bateria grampo");
    }

    @Test
    void enforcesMinimumAndMaximumLengthWithoutTruncating() {
        assertThat(PasswordPolicy.requireAcceptable("a".repeat(12))).hasSize(12);
        assertThat(PasswordPolicy.requireAcceptable("a".repeat(128))).hasSize(128);

        assertThatThrownBy(() -> PasswordPolicy.requireAcceptable("a".repeat(11)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("password must have between 12 and 128 characters");
        assertThatThrownBy(() -> PasswordPolicy.requireAcceptable("a".repeat(129)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void countsUnicodeCodePointsNotUtf16Units() {
        String emoji = "🔑"; // one code point
        assertThat(PasswordPolicy.requireAcceptable(emoji.repeat(12))).hasSize(24);
        assertThatThrownBy(() -> PasswordPolicy.requireAcceptable(emoji.repeat(129)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void normalizesEquivalentUnicodeFormsToTheSameValue() {
        String composed = "senha-forte-ção";        // ç and ã as single code points
        String decomposed = "senha-forte-ção";   // base letters plus combining marks

        assertThat(PasswordPolicy.requireAcceptable(decomposed)).isEqualTo(PasswordPolicy.requireAcceptable(composed));
        assertThat(PasswordPolicy.normalize("ﬁxo-de-cadeado")).isEqualTo("fixo-de-cadeado"); // ligature
    }

    @Test
    void rejectsNulCharacterAndNull() {
        assertThatThrownBy(() -> PasswordPolicy.requireAcceptable("senha-com-nul-" + (char) 0))
                .hasMessage("password must not contain the NUL character");
        assertThatThrownBy(() -> PasswordPolicy.requireAcceptable(null)).hasMessage("password is required");
    }

    @Test
    void messagesNeverContainThePassword() {
        assertThatThrownBy(() -> PasswordPolicy.requireAcceptable("segredo"))
                .message().doesNotContain("segredo");
    }

    @Test
    void identifiesSubmittedPasswordsAboveTheMaximum() {
        assertThat(PasswordPolicy.withinMaximumLength("a".repeat(128))).isTrue();
        assertThat(PasswordPolicy.withinMaximumLength("a".repeat(129))).isFalse();
    }
}

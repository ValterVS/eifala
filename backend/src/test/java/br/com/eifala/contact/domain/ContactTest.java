package br.com.eifala.contact.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ContactTest {

    private static final UUID ID = UUID.randomUUID();
    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");
    private static final Instant T1 = T0.plusSeconds(60);

    private static final ContactDetails FULL =
            new ContactDetails(" Maria Souza ", "+55 (11) 91234-5678", "maria@example.com");

    @Test
    void createsContactWithCompleteDetails() {
        Contact contact = Contact.create(ID, WORKSPACE_ID, FULL, T0);

        assertThat(contact.id()).isEqualTo(ID);
        assertThat(contact.workspaceId()).isEqualTo(WORKSPACE_ID);
        assertThat(contact.details().displayName()).isEqualTo("Maria Souza");
        assertThat(contact.details().phoneNumber()).isEqualTo("+55 (11) 91234-5678");
        assertThat(contact.details().email()).isEqualTo("maria@example.com");
        assertThat(contact.createdAt()).isEqualTo(T0);
        assertThat(contact.updatedAt()).isEqualTo(T0);
    }

    @Test
    void createsContactWithoutOptionalDetailsAndInventsNothing() {
        Contact contact = Contact.create(ID, WORKSPACE_ID, ContactDetails.empty(), T0);

        assertThat(contact.details().isEmpty()).isTrue();
        assertThat(contact.details().displayName()).isNull();
        assertThat(contact.details().phoneNumber()).isNull();
        assertThat(contact.details().email()).isNull();
    }

    @Test
    void normalizesBlankOptionalValuesToAbsent() {
        ContactDetails details = new ContactDetails("  ", "", "\t");

        assertThat(details).isEqualTo(ContactDetails.empty());
        assertThat(details.isEmpty()).isTrue();
    }

    @Test
    void rejectsMissingOrNilIdentifiers() {
        assertThatThrownBy(() -> Contact.create(null, WORKSPACE_ID, FULL, T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("id is required");
        assertThatThrownBy(() -> Contact.create(ID, null, FULL, T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("workspaceId is required");
        assertThatThrownBy(() -> Contact.create(ID, new UUID(0, 0), FULL, T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("workspaceId must not be the nil UUID");
        assertThatThrownBy(() -> Contact.create(ID, WORKSPACE_ID, null, T0))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("details is required");
    }

    @ParameterizedTest
    @ValueSource(strings = { "abc", "+", "11 9999-abcd", "1234567890123456", "++5511999999999" })
    void rejectsMalformedPhoneNumberWithoutEchoingIt(String phone) {
        assertThatThrownBy(() -> new ContactDetails(null, phone, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("phoneNumber has an invalid format");
    }

    @ParameterizedTest
    @ValueSource(strings = { "maria", "maria@", "@example.com", "ma ria@example.com", "a@b@c.com" })
    void rejectsMalformedEmailWithoutEchoingIt(String email) {
        assertThatThrownBy(() -> new ContactDetails(null, null, email))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("email has an invalid format");
    }

    @Test
    void updatesDetailsAsAWhole() {
        Contact contact = Contact.create(ID, WORKSPACE_ID, FULL, T0);

        contact.updateDetails(new ContactDetails("Maria S.", null, "maria@example.com"), T1);

        assertThat(contact.details().displayName()).isEqualTo("Maria S.");
        assertThat(contact.details().phoneNumber()).isNull();
        assertThat(contact.updatedAt()).isEqualTo(T1);
    }

    @Test
    void invalidUpdateLeavesContactUnchanged() {
        Contact contact = Contact.create(ID, WORKSPACE_ID, FULL, T0);

        assertThatThrownBy(() -> contact.updateDetails(null, T1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> contact.updateDetails(ContactDetails.empty(), T0.minusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(contact.details()).isEqualTo(FULL);
        assertThat(contact.updatedAt()).isEqualTo(T0);
    }

    @Test
    void workspaceAssociationIsImmutable() throws NoSuchFieldException {
        Field workspaceId = Contact.class.getDeclaredField("workspaceId");
        Field id = Contact.class.getDeclaredField("id");

        assertThat(Modifier.isFinal(workspaceId.getModifiers())).isTrue();
        assertThat(Modifier.isFinal(id.getModifiers())).isTrue();
        assertThat(Contact.class.getMethods())
                .extracting(m -> m.getName())
                .noneMatch(name -> name.startsWith("set"));
    }

    @Test
    void rejectsInconsistentStoredDates() {
        assertThatThrownBy(() -> Contact.restore(ID, WORKSPACE_ID, FULL, T1, T0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("updatedAt must not be before createdAt");
    }

    @Test
    void textRepresentationsDoNotExposePersonalData() {
        Contact contact = Contact.create(ID, WORKSPACE_ID, FULL, T0);

        assertThat(contact.toString()).doesNotContain("Maria", "91234", "maria@example.com");
        assertThat(FULL.toString())
                .isEqualTo("ContactDetails[displayName=present, phoneNumber=present, email=present]");
    }
}

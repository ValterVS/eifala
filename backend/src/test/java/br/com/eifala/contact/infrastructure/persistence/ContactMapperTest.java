package br.com.eifala.contact.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.eifala.contact.domain.Contact;
import br.com.eifala.contact.domain.ContactDetails;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ContactMapperTest {

    private static final Instant CREATED = Instant.parse("2026-01-10T12:00:00.123456789Z");
    private static final Instant UPDATED = Instant.parse("2026-01-11T12:00:00Z");

    @Test
    void roundTripWithCompleteDetails() {
        Contact original = Contact.restore(UUID.randomUUID(), UUID.randomUUID(),
                new ContactDetails("Maria Souza", "+55 (11) 91234-5678", "maria@example.com"), CREATED, UPDATED);

        Contact restored = ContactMapper.toDomain(ContactMapper.toEntity(original));

        assertThat(restored.id()).isEqualTo(original.id());
        assertThat(restored.workspaceId()).isEqualTo(original.workspaceId());
        assertThat(restored.details()).isEqualTo(original.details());
        assertThat(restored.createdAt()).isEqualTo(Instant.parse("2026-01-10T12:00:00.123456Z"));
        assertThat(restored.updatedAt()).isEqualTo(UPDATED);
    }

    @Test
    void roundTripWithoutOptionalDetailsKeepsThemAbsent() {
        Contact original = Contact.create(UUID.randomUUID(), UUID.randomUUID(), ContactDetails.empty(), UPDATED);

        ContactJpaEntity entity = ContactMapper.toEntity(original);
        Contact restored = ContactMapper.toDomain(entity);

        assertThat(entity.getDisplayName()).isNull();
        assertThat(entity.getPhoneNumber()).isNull();
        assertThat(entity.getEmail()).isNull();
        assertThat(restored.details().isEmpty()).isTrue();
    }

    @Test
    void copyMutableStateNeverTouchesIdentityOrWorkspace() {
        Contact contact = Contact.create(UUID.randomUUID(), UUID.randomUUID(), ContactDetails.empty(), CREATED);
        ContactJpaEntity entity = ContactMapper.toEntity(contact);

        contact.updateDetails(new ContactDetails("Ana", null, "ana@example.com"), UPDATED);
        ContactMapper.copyMutableState(contact, entity);

        assertThat(entity.getId()).isEqualTo(contact.id());
        assertThat(entity.getWorkspaceId()).isEqualTo(contact.workspaceId());
        assertThat(entity.getDisplayName()).isEqualTo("Ana");
        assertThat(entity.getEmail()).isEqualTo("ana@example.com");
        assertThat(entity.getUpdatedAt()).isEqualTo(UPDATED);
    }
}

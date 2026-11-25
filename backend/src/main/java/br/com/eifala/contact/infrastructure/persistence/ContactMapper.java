package br.com.eifala.contact.infrastructure.persistence;

import static br.com.eifala.shared.infrastructure.persistence.PersistenceInstants.toStoredPrecision;

import br.com.eifala.contact.domain.Contact;
import br.com.eifala.contact.domain.ContactDetails;

/** Explicit conversion between the contact domain model and its persistence representation. */
final class ContactMapper {

    private ContactMapper() {
    }

    static ContactJpaEntity toEntity(Contact contact) {
        ContactDetails details = contact.details();
        return new ContactJpaEntity(contact.id(), contact.workspaceId(), details.displayName(), details.phoneNumber(),
                details.email(), toStoredPrecision(contact.createdAt()), toStoredPrecision(contact.updatedAt()));
    }

    /** Reconstitutes through {@link Contact#restore}, so stored data is validated by the domain. */
    static Contact toDomain(ContactJpaEntity entity) {
        ContactDetails details = new ContactDetails(entity.getDisplayName(), entity.getPhoneNumber(), entity.getEmail());
        return Contact.restore(entity.getId(), entity.getWorkspaceId(), details, entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static void copyMutableState(Contact contact, ContactJpaEntity entity) {
        ContactDetails details = contact.details();
        entity.updateState(details.displayName(), details.phoneNumber(), details.email(),
                toStoredPrecision(contact.updatedAt()));
    }
}

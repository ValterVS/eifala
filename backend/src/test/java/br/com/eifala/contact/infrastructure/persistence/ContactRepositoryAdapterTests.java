package br.com.eifala.contact.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.PersistenceIntegrationTest;
import br.com.eifala.contact.application.port.ContactRepository;
import br.com.eifala.contact.domain.Contact;
import br.com.eifala.contact.domain.ContactDetails;
import br.com.eifala.shared.application.AggregateNotFoundException;
import br.com.eifala.shared.application.PageQuery;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.Workspace;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@PersistenceIntegrationTest
class ContactRepositoryAdapterTests {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");
    private static final String PHONE = "+55 11 91234-5678";

    @Autowired
    private ContactRepository repository;

    @Autowired
    private WorkspaceRepository workspaces;

    @Autowired
    private JdbcTemplate jdbc;

    private UUID workspaceA;
    private UUID workspaceB;

    @BeforeEach
    void createWorkspaces() {
        workspaceA = newWorkspace();
        workspaceB = newWorkspace();
    }

    private UUID newWorkspace() {
        Workspace workspace = Workspace.create(UUID.randomUUID(), "Empresa", T0);
        workspaces.create(workspace);
        return workspace.id();
    }

    private Contact newContact(UUID workspaceId, ContactDetails details, Instant createdAt) {
        Contact contact = Contact.create(UUID.randomUUID(), workspaceId, details, createdAt);
        repository.create(contact);
        return contact;
    }

    @Test
    void persistsAndRetrievesContactWithCompleteDetails() {
        Contact contact = newContact(workspaceA, new ContactDetails("Maria", PHONE, "maria@example.com"), T0);

        Contact found = repository.findByWorkspaceIdAndId(workspaceA, contact.id()).orElseThrow();

        assertThat(found.workspaceId()).isEqualTo(workspaceA);
        assertThat(found.details()).isEqualTo(contact.details());
        assertThat(found.createdAt()).isEqualTo(T0);
    }

    @Test
    void persistsContactWithoutOptionalDetails() {
        Contact contact = newContact(workspaceA, ContactDetails.empty(), T0);

        Contact found = repository.findByWorkspaceIdAndId(workspaceA, contact.id()).orElseThrow();

        assertThat(found.details().isEmpty()).isTrue();
    }

    @Test
    void updatesDetails() {
        Contact contact = newContact(workspaceA, new ContactDetails("Maria", PHONE, null), T0);

        contact.updateDetails(new ContactDetails("Maria Souza", null, "maria@example.com"), T0.plusSeconds(5));
        repository.update(contact);

        Contact found = repository.findByWorkspaceIdAndId(workspaceA, contact.id()).orElseThrow();
        assertThat(found.details().displayName()).isEqualTo("Maria Souza");
        assertThat(found.details().phoneNumber()).isNull();
        assertThat(found.details().email()).isEqualTo("maria@example.com");
        assertThat(found.updatedAt()).isEqualTo(T0.plusSeconds(5));
    }

    @Test
    void lookupIsScopedToTheWorkspace() {
        Contact contact = newContact(workspaceA, ContactDetails.empty(), T0);

        assertThat(repository.findByWorkspaceIdAndId(workspaceB, contact.id())).isEmpty();
    }

    @Test
    void listsOnlyContactsOfTheWorkspaceInCreationOrderWithPaging() {
        List<Contact> created = IntStream.range(0, 5)
                .mapToObj(i -> newContact(workspaceA, ContactDetails.empty(), T0.plusSeconds(i)))
                .toList();
        newContact(workspaceB, ContactDetails.empty(), T0);

        List<Contact> firstPage = repository.findByWorkspaceId(workspaceA, new PageQuery(0, 3));
        List<Contact> secondPage = repository.findByWorkspaceId(workspaceA, new PageQuery(1, 3));

        assertThat(firstPage).extracting(Contact::id)
                .containsExactly(created.get(0).id(), created.get(1).id(), created.get(2).id());
        assertThat(secondPage).extracting(Contact::id).containsExactly(created.get(3).id(), created.get(4).id());
        assertThat(repository.findByWorkspaceId(workspaceB, PageQuery.first(10))).hasSize(1);
    }

    @Test
    void samePhoneNumberMayExistInDifferentWorkspaces() {
        newContact(workspaceA, new ContactDetails(null, PHONE, "same@example.com"), T0);
        newContact(workspaceB, new ContactDetails(null, PHONE, "same@example.com"), T0);

        assertThat(repository.findByWorkspaceId(workspaceA, PageQuery.first(10))).hasSize(1);
        assertThat(repository.findByWorkspaceId(workspaceB, PageQuery.first(10))).hasSize(1);
    }

    @Test
    void rejectsUnknownWorkspace() {
        Contact orphan = Contact.create(UUID.randomUUID(), UUID.randomUUID(), ContactDetails.empty(), T0);

        assertThatThrownBy(() -> repository.create(orphan))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_contacts_workspace");
    }

    @Test
    void createWithExistingIdFromAnotherWorkspaceFailsWithoutOverwriting() {
        Contact original = newContact(workspaceA, new ContactDetails("Original", null, null), T0);
        Contact conflicting = Contact.create(original.id(), workspaceB, new ContactDetails("Impostor", null, null), T0);

        assertThatThrownBy(() -> repository.create(conflicting)).isInstanceOf(DataIntegrityViolationException.class);

        assertThat(repository.findByWorkspaceIdAndId(workspaceA, original.id()).orElseThrow().details().displayName())
                .isEqualTo("Original");
        assertThat(repository.findByWorkspaceIdAndId(workspaceB, original.id())).isEmpty();
    }

    @Test
    void updateWithConflictingWorkspaceCannotMoveOrOverwriteTheContact() {
        Contact original = newContact(workspaceA, new ContactDetails("Original", null, null), T0);
        Contact reconstitutedInOtherWorkspace = Contact.restore(original.id(), workspaceB,
                new ContactDetails("Impostor", null, null), T0, T0.plusSeconds(1));

        assertThatThrownBy(() -> repository.update(reconstitutedInOtherWorkspace))
                .isInstanceOf(AggregateNotFoundException.class);

        Contact stored = repository.findByWorkspaceIdAndId(workspaceA, original.id()).orElseThrow();
        assertThat(stored.details().displayName()).isEqualTo("Original");
    }

    @Test
    void databaseRejectsMalformedPhoneNumber() {
        assertThatThrownBy(() -> jdbc.update("insert into contacts (id, workspace_id, phone_number, created_at, updated_at)"
                + " values (?, ?, '12345678901234567890', now(), now())", UUID.randomUUID(), workspaceA))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_contacts_phone_number_format");
    }
}

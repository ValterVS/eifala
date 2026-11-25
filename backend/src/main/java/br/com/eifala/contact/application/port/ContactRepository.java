package br.com.eifala.contact.application.port;

import br.com.eifala.contact.domain.Contact;
import br.com.eifala.shared.application.PageQuery;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence contract for contacts. Every read is scoped by workspace; there is no lookup by id
 * alone and no global listing. Workspace scoping is data integrity, not authorization.
 */
public interface ContactRepository {

    /**
     * Stores a new contact. Never overwrites: an existing id (in any workspace) raises
     * {@link org.springframework.dao.DataIntegrityViolationException}.
     */
    void create(Contact contact);

    Optional<Contact> findByWorkspaceIdAndId(UUID workspaceId, UUID id);

    /** Contacts of a workspace ordered by creation time, then id. */
    List<Contact> findByWorkspaceId(UUID workspaceId, PageQuery page);

    /**
     * Stores the current details and updatedAt. The row is located by the contact's own
     * workspaceId and id, so a contact can never be moved to, or overwrite data of, another workspace.
     *
     * @throws br.com.eifala.shared.application.AggregateNotFoundException if no such contact
     *         exists in that workspace
     */
    void update(Contact contact);
}

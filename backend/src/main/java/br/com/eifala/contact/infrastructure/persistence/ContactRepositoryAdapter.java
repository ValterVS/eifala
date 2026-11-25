package br.com.eifala.contact.infrastructure.persistence;

import br.com.eifala.contact.application.port.ContactRepository;
import br.com.eifala.contact.domain.Contact;
import br.com.eifala.shared.application.AggregateNotFoundException;
import br.com.eifala.shared.application.PageQuery;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** JPA implementation of {@link ContactRepository}. Writes are flushed so constraint violations surface here. */
@Repository
@Transactional
class ContactRepositoryAdapter implements ContactRepository {

    private static final Sort CREATION_ORDER = Sort.by("createdAt", "id");

    private final ContactJpaRepository jpaRepository;
    private final EntityManager entityManager;

    ContactRepositoryAdapter(ContactJpaRepository jpaRepository, EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
    }

    @Override
    public void create(Contact contact) {
        entityManager.persist(ContactMapper.toEntity(contact));
        entityManager.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Contact> findByWorkspaceIdAndId(UUID workspaceId, UUID id) {
        return jpaRepository.findByWorkspaceIdAndId(workspaceId, id).map(ContactMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Contact> findByWorkspaceId(UUID workspaceId, PageQuery page) {
        return jpaRepository.findByWorkspaceId(workspaceId, PageRequest.of(page.page(), page.size(), CREATION_ORDER))
                .stream()
                .map(ContactMapper::toDomain)
                .toList();
    }

    @Override
    public void update(Contact contact) {
        ContactJpaEntity entity = jpaRepository.findByWorkspaceIdAndId(contact.workspaceId(), contact.id())
                .orElseThrow(() -> new AggregateNotFoundException("Contact", contact.id()));
        ContactMapper.copyMutableState(contact, entity);
        entityManager.flush();
    }
}

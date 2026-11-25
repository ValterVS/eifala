package br.com.eifala;

import br.com.eifala.contact.application.port.ContactRepository;
import br.com.eifala.contact.domain.Contact;
import br.com.eifala.contact.domain.ContactDetails;
import br.com.eifala.integration.application.port.ChannelRepository;
import br.com.eifala.integration.domain.Channel;
import br.com.eifala.integration.domain.ChannelType;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.Workspace;
import java.time.Instant;
import java.util.UUID;

/** Persists a workspace with one contact and one channel through the real repositories. */
public final class PersistenceFixtures {

    private PersistenceFixtures() {
    }

    public record Tenant(UUID workspaceId, Contact contact, Channel channel) {
    }

    public static Tenant createTenant(WorkspaceRepository workspaces, ContactRepository contacts,
            ChannelRepository channels, Instant at) {
        Workspace workspace = Workspace.create(UUID.randomUUID(), "Empresa", at);
        workspaces.create(workspace);
        Contact contact = Contact.create(UUID.randomUUID(), workspace.id(),
                new ContactDetails("Cliente", "+55 11 90000-0000", null), at);
        contacts.create(contact);
        Channel channel = Channel.create(UUID.randomUUID(), workspace.id(), "WhatsApp", ChannelType.WHATSAPP, at);
        channels.create(channel);
        return new Tenant(workspace.id(), contact, channel);
    }
}

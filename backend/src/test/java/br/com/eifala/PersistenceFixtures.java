package br.com.eifala;

import br.com.eifala.contact.application.port.ContactRepository;
import br.com.eifala.contact.domain.Contact;
import br.com.eifala.contact.domain.ContactDetails;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.identity.domain.EmailAddress;
import br.com.eifala.identity.domain.User;
import br.com.eifala.integration.application.port.ChannelRepository;
import br.com.eifala.integration.domain.Channel;
import br.com.eifala.integration.domain.ChannelType;
import br.com.eifala.workspace.application.port.WorkspaceMembershipRepository;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.Workspace;
import br.com.eifala.workspace.domain.WorkspaceMembership;
import br.com.eifala.workspace.domain.WorkspaceRole;
import java.time.Instant;
import java.util.UUID;

/** Persists tenants, users and memberships through the real repositories, with fresh random identifiers. */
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

    /** Creates an active user with a unique e-mail address. */
    public static User createUser(UserRepository users, Instant at) {
        UUID id = UUID.randomUUID();
        User user = User.create(id, EmailAddress.of("user-" + id + "@example.test"), "Pessoa de Teste", at);
        users.create(user);
        return user;
    }

    /** Creates a new user who is an active member of the workspace with the given role. */
    public static UUID createMember(UserRepository users, WorkspaceMembershipRepository memberships,
            UUID workspaceId, WorkspaceRole role, Instant at) {
        User user = createUser(users, at);
        memberships.create(WorkspaceMembership.grant(workspaceId, user.id(), role, at));
        return user.id();
    }
}

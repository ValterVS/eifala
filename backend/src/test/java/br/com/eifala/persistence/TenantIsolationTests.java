package br.com.eifala.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.PersistenceFixtures;
import br.com.eifala.PersistenceFixtures.Tenant;
import br.com.eifala.PersistenceIntegrationTest;
import br.com.eifala.contact.application.port.ContactRepository;
import br.com.eifala.contact.domain.Contact;
import br.com.eifala.contact.domain.ContactDetails;
import br.com.eifala.conversation.application.port.ConversationRepository;
import br.com.eifala.conversation.application.port.VersionedConversation;
import br.com.eifala.conversation.domain.Conversation;
import br.com.eifala.conversation.domain.ConversationStatus;
import br.com.eifala.integration.application.port.ChannelRepository;
import br.com.eifala.integration.domain.Channel;
import br.com.eifala.messaging.application.port.MessageRepository;
import br.com.eifala.messaging.domain.Message;
import br.com.eifala.messaging.domain.MessageAuthorType;
import br.com.eifala.messaging.domain.MessageDirection;
import br.com.eifala.shared.application.AggregateNotFoundException;
import br.com.eifala.shared.application.PageQuery;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Proves that PostgreSQL itself, not only the Java domain, keeps workspaces apart. Raw SQL runs
 * through {@link JdbcTemplate} in auto-commit mode, so each constraint is evaluated per statement.
 * This is relational integrity, not authorization: there is no authenticated identity yet.
 */
@PersistenceIntegrationTest
class TenantIsolationTests {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");
    private static final PageQuery PAGE = PageQuery.first(50);

    @Autowired
    private WorkspaceRepository workspaces;

    @Autowired
    private ContactRepository contacts;

    @Autowired
    private ChannelRepository channels;

    @Autowired
    private ConversationRepository conversations;

    @Autowired
    private MessageRepository messages;

    @Autowired
    private JdbcTemplate jdbc;

    private Tenant a;
    private Tenant b;
    private Conversation conversationA;
    private Conversation conversationB;
    private Message messageA;
    private Message messageB;

    @BeforeEach
    void createTwoIndependentWorkspaces() {
        a = PersistenceFixtures.createTenant(workspaces, contacts, channels, T0);
        b = PersistenceFixtures.createTenant(workspaces, contacts, channels, T0);
        conversationA = startConversation(a);
        conversationB = startConversation(b);
        messageA = recordInbound(a, conversationA, "mensagem da empresa A");
        messageB = recordInbound(b, conversationB, "mensagem da empresa B");
    }

    private Conversation startConversation(Tenant tenant) {
        Conversation conversation = Conversation.startWithAi(UUID.randomUUID(), tenant.contact(), tenant.channel(), T0);
        conversations.create(conversation);
        return conversation;
    }

    private Message recordInbound(Tenant tenant, Conversation conversation, String content) {
        Message message = Message.receivedFromContact(UUID.randomUUID(), conversation, tenant.contact(), content, T0,
                T0);
        messages.record(message);
        return message;
    }

    // --- Repositories never return another workspace's data -------------------------------------

    @Test
    void repositoriesOfWorkspaceAReturnOnlyWorkspaceAData() {
        assertThat(contacts.findByWorkspaceId(a.workspaceId(), PAGE)).extracting(Contact::id)
                .containsExactly(a.contact().id());
        assertThat(channels.findByWorkspaceId(a.workspaceId(), PAGE)).extracting(Channel::id)
                .containsExactly(a.channel().id());
        assertThat(conversations.findByWorkspaceId(a.workspaceId(), PAGE)).extracting(v -> v.conversation().id())
                .containsExactly(conversationA.id());
        assertThat(messages.findByWorkspaceIdAndConversationId(a.workspaceId(), conversationA.id(), PAGE))
                .extracting(Message::id).containsExactly(messageA.id());
    }

    @Test
    void lookingUpWorkspaceBIdsThroughWorkspaceAFindsNothing() {
        assertThat(contacts.findByWorkspaceIdAndId(a.workspaceId(), b.contact().id())).isEmpty();
        assertThat(channels.findByWorkspaceIdAndId(a.workspaceId(), b.channel().id())).isEmpty();
        assertThat(conversations.findByWorkspaceIdAndId(a.workspaceId(), conversationB.id())).isEmpty();
        assertThat(conversations.findByWorkspaceIdAndStatus(a.workspaceId(), ConversationStatus.AI_HANDLING, PAGE))
                .extracting(v -> v.conversation().id()).containsExactly(conversationA.id());
        assertThat(messages.findByWorkspaceIdAndId(a.workspaceId(), messageB.id())).isEmpty();
        assertThat(messages.findByWorkspaceIdAndConversationId(a.workspaceId(), conversationB.id(), PAGE)).isEmpty();
    }

    // --- The database rejects cross-workspace references (raw SQL, bypassing Java) -------------

    @Test
    void conversationCannotReferenceContactOfAnotherWorkspace() {
        assertThatThrownBy(() -> insertConversation(a.workspaceId(), b.contact().id(), a.channel().id()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_conversations_contact");
    }

    @Test
    void conversationCannotReferenceChannelOfAnotherWorkspace() {
        assertThatThrownBy(() -> insertConversation(a.workspaceId(), a.contact().id(), b.channel().id()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_conversations_channel");
    }

    @Test
    void messageCannotReferenceConversationOfAnotherWorkspace() {
        assertThatThrownBy(() -> jdbc.update("insert into messages (id, workspace_id, conversation_id, direction,"
                        + " author_type, author_id, content, occurred_at, recorded_at)"
                        + " values (?, ?, ?, 'OUTBOUND', 'AI', null, 'x', ?, ?)",
                UUID.randomUUID(), a.workspaceId(), conversationB.id(), Timestamp.from(T0), Timestamp.from(T0)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_messages_conversation");
    }

    @ParameterizedTest
    @ValueSource(strings = { "contacts", "channels", "conversations" })
    void ownershipCannotBeMovedToAnotherWorkspaceBySql(String table) {
        UUID rowOfA = switch (table) {
            case "contacts" -> a.contact().id();
            case "channels" -> a.channel().id();
            default -> conversationA.id();
        };

        assertThatThrownBy(() -> jdbc.update("update " + table + " set workspace_id = ? where id = ?",
                b.workspaceId(), rowOfA))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("workspace_id of " + table + " is immutable");
    }

    @Test
    void unreferencedContactCannotBeMovedEither() {
        Contact lonely = Contact.create(UUID.randomUUID(), a.workspaceId(),
                ContactDetails.empty(), T0);
        contacts.create(lonely);

        assertThatThrownBy(() -> jdbc.update("update contacts set workspace_id = ? where id = ?", b.workspaceId(),
                lonely.id()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(contacts.findByWorkspaceIdAndId(a.workspaceId(), lonely.id())).isPresent();
    }

    // --- Bypassing domain factories through restore() and the JPA path --------------------------

    @Test
    void reconstitutedConversationMixingWorkspacesIsRejectedByTheDatabase() {
        Conversation mixed = Conversation.restore(UUID.randomUUID(), a.workspaceId(), b.contact().id(),
                a.channel().id(), ConversationStatus.AI_HANDLING, null, T0, T0, null);

        assertThatThrownBy(() -> conversations.create(mixed))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_conversations_contact");
        assertThat(conversations.findByWorkspaceId(a.workspaceId(), PAGE)).hasSize(1);
    }

    @Test
    void reconstitutedMessagePointingToAnotherWorkspaceConversationIsRejected() {
        Message mixed = Message.restore(UUID.randomUUID(), a.workspaceId(), conversationB.id(),
                MessageDirection.OUTBOUND, MessageAuthorType.AI, null, "x", T0, T0);

        assertThatThrownBy(() -> messages.record(mixed))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_messages_conversation");
    }

    @Test
    void conflictingIdsNeverOverwriteAnotherWorkspaceData() {
        Contact contactWithIdOfB = Contact.create(b.contact().id(), a.workspaceId(),
                ContactDetails.empty(), T0);
        Message messageWithIdOfB = Message.restore(messageB.id(), a.workspaceId(), conversationA.id(),
                MessageDirection.OUTBOUND, MessageAuthorType.AI, null, "sobrescrita", T0, T0);
        Conversation conversationWithIdOfB = Conversation.restore(conversationB.id(), a.workspaceId(),
                a.contact().id(), a.channel().id(), ConversationStatus.CLOSED, null, T0, T0, T0);

        assertThatThrownBy(() -> contacts.create(contactWithIdOfB)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> messages.record(messageWithIdOfB)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> conversations.create(conversationWithIdOfB))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> conversations.update(conversationWithIdOfB, 0))
                .isInstanceOf(AggregateNotFoundException.class);

        assertThat(contacts.findByWorkspaceIdAndId(b.workspaceId(), b.contact().id()).orElseThrow().details())
                .isEqualTo(b.contact().details());
        assertThat(messages.findByWorkspaceIdAndId(b.workspaceId(), messageB.id()).orElseThrow().content())
                .isEqualTo("mensagem da empresa B");
        VersionedConversation storedB = conversations.findByWorkspaceIdAndId(b.workspaceId(), conversationB.id())
                .orElseThrow();
        assertThat(storedB.conversation().status()).isEqualTo(ConversationStatus.AI_HANDLING);
        assertThat(storedB.version()).isZero();
    }

    private int insertConversation(UUID workspaceId, UUID contactId, UUID channelId) {
        return jdbc.update("insert into conversations (id, workspace_id, contact_id, channel_id, status,"
                        + " created_at, updated_at, version) values (?, ?, ?, ?, 'AI_HANDLING', ?, ?, 0)",
                UUID.randomUUID(), workspaceId, contactId, channelId, Timestamp.from(T0), Timestamp.from(T0));
    }
}

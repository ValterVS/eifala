package br.com.eifala.messaging.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import br.com.eifala.PersistenceFixtures;
import br.com.eifala.PersistenceFixtures.Tenant;
import br.com.eifala.PersistenceIntegrationTest;
import br.com.eifala.contact.application.port.ContactRepository;
import br.com.eifala.contact.domain.Contact;
import br.com.eifala.contact.domain.ContactDetails;
import br.com.eifala.conversation.application.port.ConversationRepository;
import br.com.eifala.conversation.domain.Conversation;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.integration.application.port.ChannelRepository;
import br.com.eifala.messaging.application.port.MessageRepository;
import br.com.eifala.messaging.domain.Message;
import br.com.eifala.messaging.domain.MessageAuthorType;
import br.com.eifala.shared.application.PageQuery;
import br.com.eifala.workspace.application.port.WorkspaceMembershipRepository;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.WorkspaceRole;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@PersistenceIntegrationTest
class MessageRepositoryAdapterTests {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");

    @Autowired
    private MessageRepository repository;

    @Autowired
    private ConversationRepository conversations;

    @Autowired
    private WorkspaceRepository workspaces;

    @Autowired
    private ContactRepository contacts;

    @Autowired
    private ChannelRepository channels;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private UserRepository users;

    @Autowired
    private WorkspaceMembershipRepository memberships;

    private Tenant tenant;
    private Conversation conversation;
    private long version;
    private UUID agent;

    @BeforeEach
    void createConversation() {
        tenant = PersistenceFixtures.createTenant(workspaces, contacts, channels, T0);
        agent = PersistenceFixtures.createMember(users, memberships, tenant.workspaceId(), WorkspaceRole.AGENT, T0);
        conversation = Conversation.startWithAi(UUID.randomUUID(), tenant.contact(), tenant.channel(), T0);
        version = conversations.create(conversation);
    }

    private Message inbound(String content, Instant occurredAt, Instant recordedAt) {
        Message message = Message.receivedFromContact(UUID.randomUUID(), conversation, tenant.contact(), content,
                occurredAt, recordedAt);
        repository.record(message);
        return message;
    }

    private List<Message> history(int page, int size) {
        return repository.findByWorkspaceIdAndConversationId(tenant.workspaceId(), conversation.id(),
                new PageQuery(page, size));
    }

    @Test
    void persistsEverySupportedAuthorType() {
        Message fromContact = inbound("Oi", T0, T0);
        Message fromAi = Message.producedByAi(UUID.randomUUID(), conversation, "Olá! Como posso ajudar?",
                T0.plusSeconds(1), T0.plusSeconds(1));
        repository.record(fromAi);

        conversation.requestHuman(T0.plusSeconds(2));
        version = conversations.update(conversation, version);
        conversation.assignAgent(agent, T0.plusSeconds(3));
        version = conversations.update(conversation, version);
        Message fromAgent = Message.producedByAgent(UUID.randomUUID(), conversation, agent, "Sou a Ana.",
                T0.plusSeconds(4), T0.plusSeconds(4));
        repository.record(fromAgent);

        assertThat(history(0, 10))
                .extracting(Message::authorType, Message::authorId)
                .containsExactly(
                        tuple(MessageAuthorType.CONTACT, fromContact.authorId()),
                        tuple(MessageAuthorType.AI, fromAi.authorId()),
                        tuple(MessageAuthorType.HUMAN_AGENT, fromAgent.authorId()));
    }

    @Test
    void preservesWhitespaceAndLineBreaks() {
        String original = "  Bom dia!\n\n  Linha 2\t\r\n🙂  ";
        Message message = inbound(original, T0, T0);

        assertThat(repository.findByWorkspaceIdAndId(tenant.workspaceId(), message.id()).orElseThrow().content())
                .isEqualTo(original);
    }

    @Test
    void returnsHistoryInChronologicalOrderIncludingLateMessages() {
        Message second = inbound("segunda", T0.plusSeconds(20), T0.plusSeconds(20));
        Message third = inbound("terceira", T0.plusSeconds(30), T0.plusSeconds(30));
        // Delivered last, but happened first (e.g. sent while the contact was offline).
        Message lateFirst = inbound("primeira (atrasada)", T0.plusSeconds(10), T0.plusSeconds(40));

        assertThat(history(0, 10)).extracting(Message::id).containsExactly(lateFirst.id(), second.id(), third.id());
    }

    @Test
    void breaksTimestampTiesDeterministicallyById() {
        List<Message> sameInstant = IntStream.range(0, 4).mapToObj(i -> inbound("msg " + i, T0, T0)).toList();

        // PostgreSQL orders UUIDs by their bytes, which matches the lowercase hex string order.
        List<UUID> expected = sameInstant.stream().map(Message::id)
                .sorted(Comparator.comparing(UUID::toString)).toList();
        assertThat(history(0, 10)).extracting(Message::id).containsExactlyElementsOf(expected);
        assertThat(history(0, 10)).extracting(Message::id).containsExactlyElementsOf(expected);
    }

    @Test
    void paginatesHistory() {
        List<Message> created = IntStream.range(0, 5)
                .mapToObj(i -> inbound("msg " + i, T0.plusSeconds(i), T0.plusSeconds(i))).toList();

        assertThat(history(0, 2)).extracting(Message::id).containsExactly(created.get(0).id(), created.get(1).id());
        assertThat(history(2, 2)).extracting(Message::id).containsExactly(created.get(4).id());
        assertThat(history(3, 2)).isEmpty();
    }

    @Test
    void oldMessagesRemainReadableAfterConversationChangesAndCloses() {
        Message fromAi = Message.producedByAi(UUID.randomUUID(), conversation, "Resposta automática", T0, T0);
        repository.record(fromAi);

        conversation.requestHuman(T0.plusSeconds(1));
        version = conversations.update(conversation, version);
        conversation.close(T0.plusSeconds(2));
        conversations.update(conversation, version);

        Message found = repository.findByWorkspaceIdAndId(tenant.workspaceId(), fromAi.id()).orElseThrow();
        assertThat(found.authorType()).isEqualTo(MessageAuthorType.AI);
        assertThat(history(0, 10)).extracting(Message::id).containsExactly(fromAi.id());
    }

    @Test
    void recordingAnExistingIdFailsAndKeepsOriginalContent() {
        Message original = inbound("original", T0, T0);
        Message duplicate = Message.receivedFromContact(original.id(), conversation, tenant.contact(), "adulterada",
                T0, T0.plusSeconds(1));

        assertThatThrownBy(() -> repository.record(duplicate)).isInstanceOf(DataIntegrityViolationException.class);

        assertThat(repository.findByWorkspaceIdAndId(tenant.workspaceId(), original.id()).orElseThrow().content())
                .isEqualTo("original");
    }

    @Test
    void queriesAreScopedToTheWorkspace() {
        Message message = inbound("Oi", T0, T0);
        Tenant other = PersistenceFixtures.createTenant(workspaces, contacts, channels, T0);

        assertThat(repository.findByWorkspaceIdAndId(other.workspaceId(), message.id())).isEmpty();
        assertThat(repository.findByWorkspaceIdAndConversationId(other.workspaceId(), conversation.id(),
                PageQuery.first(10))).isEmpty();
    }

    @Test
    void databaseRejectsAuthorIncompatibleWithDirection() {
        assertThatThrownBy(() -> insertRaw("OUTBOUND", "CONTACT", tenant.contact().id(), T0, T0))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_messages_direction_matches_author");
        assertThatThrownBy(() -> insertRaw("INBOUND", "AI", null, T0, T0))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_messages_direction_matches_author");
    }

    @Test
    void databaseRejectsAuthorIdPresenceMismatch() {
        assertThatThrownBy(() -> insertRaw("OUTBOUND", "AI", agent, T0, T0))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_messages_author_id_presence");
        assertThatThrownBy(() -> insertRaw("OUTBOUND", "HUMAN_AGENT", null, T0, T0))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_messages_author_id_presence");
    }

    @Test
    void databaseRejectsInboundMessageFromAContactOtherThanTheConversationContact() {
        UUID otherContactInSameWorkspace = UUID.randomUUID();
        contacts.create(Contact.create(otherContactInSameWorkspace, tenant.workspaceId(),
                ContactDetails.empty(), T0));

        assertThatThrownBy(() -> insertRaw("INBOUND", "CONTACT", otherContactInSameWorkspace, T0, T0))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_messages_contact_author");
    }

    @Test
    void databaseEnforcesClockSkewToleranceButAcceptsLateMessages() {
        assertThatThrownBy(() -> insertRaw("INBOUND", "CONTACT", tenant.contact().id(),
                T0.plusSeconds(5 * 60 + 1), T0))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_messages_clock_skew");
        assertThat(insertRaw("INBOUND", "CONTACT", tenant.contact().id(), T0.plusSeconds(5 * 60), T0)).isEqualTo(1);
        assertThat(insertRaw("INBOUND", "CONTACT", tenant.contact().id(), T0.minusSeconds(86_400 * 30), T0))
                .isEqualTo(1);
    }

    @Test
    void databaseRejectsUpdatesToRecordedMessages() {
        Message message = inbound("original", T0, T0);

        assertThatThrownBy(() -> jdbc.update("update messages set content = 'alterada' where id = ?", message.id()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("messages are immutable");
    }

    private int insertRaw(String direction, String authorType, UUID authorId, Instant occurredAt, Instant recordedAt) {
        return jdbc.update("insert into messages (id, workspace_id, conversation_id, direction, author_type, author_id,"
                        + " content, occurred_at, recorded_at) values (?, ?, ?, ?, ?, ?, 'x', ?, ?)",
                UUID.randomUUID(), tenant.workspaceId(), conversation.id(), direction, authorType, authorId,
                Timestamp.from(occurredAt), Timestamp.from(recordedAt));
    }
}

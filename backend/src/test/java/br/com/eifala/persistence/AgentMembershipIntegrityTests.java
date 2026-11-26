package br.com.eifala.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.PersistenceFixtures;
import br.com.eifala.PersistenceFixtures.Tenant;
import br.com.eifala.PersistenceIntegrationTest;
import br.com.eifala.contact.application.port.ContactRepository;
import br.com.eifala.conversation.application.port.ConversationRepository;
import br.com.eifala.conversation.application.port.VersionedConversation;
import br.com.eifala.conversation.domain.Conversation;
import br.com.eifala.conversation.domain.ConversationStatus;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.integration.application.port.ChannelRepository;
import br.com.eifala.messaging.application.port.MessageRepository;
import br.com.eifala.messaging.domain.Message;
import br.com.eifala.messaging.domain.MessageAuthorType;
import br.com.eifala.shared.application.PageQuery;
import br.com.eifala.workspace.application.port.WorkspaceMembershipRepository;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.WorkspaceMembership;
import br.com.eifala.workspace.domain.WorkspaceRole;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Proves in PostgreSQL (raw SQL, bypassing the Java domain) that agents referenced by conversations
 * and messages are members of the same workspace, and that history survives membership deactivation.
 * Relational membership only: whether an agent may act now is an application decision.
 */
@PersistenceIntegrationTest
class AgentMembershipIntegrityTests {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");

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
    private UserRepository users;

    @Autowired
    private WorkspaceMembershipRepository memberships;

    @Autowired
    private JdbcTemplate jdbc;

    private Tenant a;
    private Tenant b;
    private UUID agentOfA;
    private UUID agentOnlyOfB;

    @BeforeEach
    void createTwoWorkspacesWithAgents() {
        a = PersistenceFixtures.createTenant(workspaces, contacts, channels, T0);
        b = PersistenceFixtures.createTenant(workspaces, contacts, channels, T0);
        agentOfA = PersistenceFixtures.createMember(users, memberships, a.workspaceId(), WorkspaceRole.AGENT, T0);
        agentOnlyOfB = PersistenceFixtures.createMember(users, memberships, b.workspaceId(), WorkspaceRole.AGENT, T0);
    }

    // --- conversations.assigned_agent_id --------------------------------------------------------

    @Test
    void acceptsAgentWhoIsMemberOfTheConversationWorkspace() {
        assertThat(insertConversation(a, "HUMAN_HANDLING", agentOfA)).isEqualTo(1);
    }

    @Test
    void rejectsAgentWhoIsMemberOnlyOfAnotherWorkspace() {
        assertThatThrownBy(() -> insertConversation(a, "HUMAN_HANDLING", agentOnlyOfB))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_conversations_assigned_agent");
    }

    @Test
    void rejectsAgentWhoDoesNotExist() {
        assertThatThrownBy(() -> insertConversation(a, "HUMAN_HANDLING", UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_conversations_assigned_agent");
    }

    @Test
    void rejectsReassigningAnExistingConversationToAnAgentOfAnotherWorkspace() {
        UUID conversationId = assignedConversation(a, agentOfA).id();

        assertThatThrownBy(() -> jdbc.update("update conversations set assigned_agent_id = ? where id = ?",
                agentOnlyOfB, conversationId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_conversations_assigned_agent");
    }

    @Test
    void unassignedConversationsRemainValid() {
        assertThat(insertConversation(a, "AI_HANDLING", null)).isEqualTo(1);
        assertThat(insertConversation(a, "WAITING_FOR_HUMAN", null)).isEqualTo(1);
    }

    // --- messages authored by human agents -------------------------------------------------------

    @Test
    void acceptsHumanMessageFromAMemberOfTheMessageWorkspace() {
        Conversation conversation = assignedConversation(a, agentOfA);

        assertThat(insertAgentMessage(a.workspaceId(), conversation.id(), agentOfA)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from messages where conversation_id = ?"
                + " and human_agent_author_id = ?", Integer.class, conversation.id(), agentOfA)).isEqualTo(1);
    }

    @Test
    void rejectsHumanMessageAuthoredByAnAgentOfAnotherWorkspace() {
        Conversation conversation = assignedConversation(a, agentOfA);

        assertThatThrownBy(() -> insertAgentMessage(a.workspaceId(), conversation.id(), agentOnlyOfB))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_messages_human_agent_author");
    }

    @Test
    void rejectsHumanMessageAuthoredByAnUnknownUser() {
        Conversation conversation = assignedConversation(a, agentOfA);

        assertThatThrownBy(() -> insertAgentMessage(a.workspaceId(), conversation.id(), UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_messages_human_agent_author");
    }

    @Test
    void contactAndAiMessagesAreNotAffectedByTheAgentConstraint() {
        Conversation conversation = Conversation.startWithAi(UUID.randomUUID(), a.contact(), a.channel(), T0);
        conversations.create(conversation);

        messages.record(Message.receivedFromContact(UUID.randomUUID(), conversation, a.contact(), "Oi", T0, T0));
        messages.record(Message.producedByAi(UUID.randomUUID(), conversation, "Olá!", T0, T0));

        assertThat(jdbc.queryForObject("select count(*) from messages where conversation_id = ?"
                + " and human_agent_author_id is null", Integer.class, conversation.id())).isEqualTo(2);
    }

    // --- history survives membership deactivation -----------------------------------------------

    @Test
    void deactivatingAMembershipPreservesHistoricalMessagesAndClosedConversations() {
        Conversation conversation = assignedConversation(a, agentOfA);
        Message reply = Message.producedByAgent(UUID.randomUUID(), conversation, agentOfA, "Resolvido.",
                T0.plusSeconds(4), T0.plusSeconds(4));
        messages.record(reply);
        VersionedConversation beforeClosing = reload(conversation);
        beforeClosing.conversation().close(T0.plusSeconds(5));
        conversations.update(beforeClosing.conversation(), beforeClosing.version());

        WorkspaceMembership membership = memberships.findByWorkspaceIdAndUserId(a.workspaceId(), agentOfA)
                .orElseThrow();
        membership.deactivate(T0.plusSeconds(6));
        memberships.update(membership);

        VersionedConversation closed = reload(conversation);
        assertThat(closed.conversation().status()).isEqualTo(ConversationStatus.CLOSED);
        assertThat(closed.conversation().assignedAgentId()).contains(agentOfA);
        assertThat(messages.findByWorkspaceIdAndConversationId(a.workspaceId(), conversation.id(),
                PageQuery.first(10)))
                .filteredOn(message -> message.authorType() == MessageAuthorType.HUMAN_AGENT)
                .extracting(Message::authorId)
                .containsExactly(java.util.Optional.of(agentOfA));
    }

    @Test
    void membershipsReferencedByHistoryCannotBeDeleted() {
        assignedConversation(a, agentOfA);

        assertThatThrownBy(() -> jdbc.update("delete from workspace_memberships where workspace_id = ? and user_id = ?",
                a.workspaceId(), agentOfA))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_conversations_assigned_agent");
    }

    private Conversation assignedConversation(Tenant tenant, UUID agent) {
        Conversation conversation = Conversation.startWaitingForHuman(UUID.randomUUID(), tenant.contact(),
                tenant.channel(), T0);
        conversation.assignAgent(agent, T0.plusSeconds(1));
        conversations.create(conversation);
        return conversation;
    }

    private VersionedConversation reload(Conversation conversation) {
        return conversations.findByWorkspaceIdAndId(conversation.workspaceId(), conversation.id()).orElseThrow();
    }

    private int insertConversation(Tenant tenant, String status, UUID agent) {
        return jdbc.update("insert into conversations (id, workspace_id, contact_id, channel_id, status,"
                        + " assigned_agent_id, created_at, updated_at, version) values (?, ?, ?, ?, ?, ?, ?, ?, 0)",
                UUID.randomUUID(), tenant.workspaceId(), tenant.contact().id(), tenant.channel().id(), status, agent,
                Timestamp.from(T0), Timestamp.from(T0));
    }

    private int insertAgentMessage(UUID workspaceId, UUID conversationId, UUID author) {
        return jdbc.update("insert into messages (id, workspace_id, conversation_id, direction, author_type,"
                        + " author_id, content, occurred_at, recorded_at)"
                        + " values (?, ?, ?, 'OUTBOUND', 'HUMAN_AGENT', ?, 'Olá', ?, ?)",
                UUID.randomUUID(), workspaceId, conversationId, author, Timestamp.from(T0), Timestamp.from(T0));
    }
}

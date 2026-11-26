package br.com.eifala.conversation.infrastructure.persistence;

import static br.com.eifala.conversation.domain.ConversationStatus.AI_HANDLING;
import static br.com.eifala.conversation.domain.ConversationStatus.CLOSED;
import static br.com.eifala.conversation.domain.ConversationStatus.HUMAN_HANDLING;
import static br.com.eifala.conversation.domain.ConversationStatus.WAITING_FOR_HUMAN;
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
import br.com.eifala.shared.application.AggregateNotFoundException;
import br.com.eifala.shared.application.PageQuery;
import br.com.eifala.workspace.application.port.WorkspaceMembershipRepository;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.WorkspaceRole;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@PersistenceIntegrationTest
class ConversationRepositoryAdapterTests {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");

    @Autowired
    private ConversationRepository repository;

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

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Tenant tenant;
    private UUID agentA;
    private UUID agentB;

    @BeforeEach
    void createTenantWithAgents() {
        tenant = PersistenceFixtures.createTenant(workspaces, contacts, channels, T0);
        agentA = PersistenceFixtures.createMember(users, memberships, tenant.workspaceId(), WorkspaceRole.AGENT, T0);
        agentB = PersistenceFixtures.createMember(users, memberships, tenant.workspaceId(), WorkspaceRole.AGENT, T0);
    }

    private Conversation waitingForHuman() {
        Conversation conversation = Conversation.startWaitingForHuman(UUID.randomUUID(), tenant.contact(),
                tenant.channel(), T0);
        repository.create(conversation);
        return conversation;
    }

    private VersionedConversation reload(Conversation conversation) {
        return repository.findByWorkspaceIdAndId(tenant.workspaceId(), conversation.id()).orElseThrow();
    }

    @Test
    void persistsAndRetrievesWithInitialVersion() {
        Conversation conversation = Conversation.startWithAi(UUID.randomUUID(), tenant.contact(), tenant.channel(), T0);

        long version = repository.create(conversation);

        VersionedConversation found = reload(conversation);
        assertThat(version).isZero();
        assertThat(found.version()).isZero();
        assertThat(found.conversation().status()).isEqualTo(AI_HANDLING);
        assertThat(found.conversation().contactId()).isEqualTo(tenant.contact().id());
        assertThat(found.conversation().channelId()).isEqualTo(tenant.channel().id());
        assertThat(found.conversation().assignedAgentId()).isEmpty();
        assertThat(found.conversation().closedAt()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(ConversationStatus.class)
    void persistsEveryValidStatus(ConversationStatus status) {
        UUID agent = status == HUMAN_HANDLING || status == CLOSED ? agentA : null;
        Instant closedAt = status == CLOSED ? T0.plusSeconds(5) : null;
        Conversation conversation = Conversation.restore(UUID.randomUUID(), tenant.workspaceId(),
                tenant.contact().id(), tenant.channel().id(), status, agent, T0, T0.plusSeconds(5), closedAt);

        repository.create(conversation);

        Conversation found = reload(conversation).conversation();
        assertThat(found.status()).isEqualTo(status);
        assertThat(found.assignedAgentId()).isEqualTo(conversation.assignedAgentId());
        assertThat(found.closedAt()).isEqualTo(conversation.closedAt());
    }

    @Test
    void persistsTransitionsUntilClosingAndKeepsLastAgent() {
        Conversation conversation = Conversation.startWithAi(UUID.randomUUID(), tenant.contact(), tenant.channel(), T0);
        long version = repository.create(conversation);

        conversation.requestHuman(T0.plusSeconds(1));
        version = repository.update(conversation, version);
        conversation.assignAgent(agentA, T0.plusSeconds(2));
        version = repository.update(conversation, version);
        conversation.transferTo(agentB, T0.plusSeconds(3));
        version = repository.update(conversation, version);
        conversation.close(T0.plusSeconds(4));
        version = repository.update(conversation, version);

        VersionedConversation found = reload(conversation);
        assertThat(version).isEqualTo(4);
        assertThat(found.version()).isEqualTo(4);
        assertThat(found.conversation().status()).isEqualTo(CLOSED);
        assertThat(found.conversation().assignedAgentId()).contains(agentB);
        assertThat(found.conversation().closedAt()).contains(T0.plusSeconds(4));
        assertThat(found.conversation().updatedAt()).isEqualTo(T0.plusSeconds(4));
    }

    @Test
    void listsByWorkspaceAndByStatusWithinTheWorkspaceOnly() {
        Conversation ai = Conversation.startWithAi(UUID.randomUUID(), tenant.contact(), tenant.channel(), T0);
        repository.create(ai);
        Conversation waiting = waitingForHuman();
        Tenant other = PersistenceFixtures.createTenant(workspaces, contacts, channels, T0);
        repository.create(Conversation.startWaitingForHuman(UUID.randomUUID(), other.contact(), other.channel(), T0));

        assertThat(repository.findByWorkspaceId(tenant.workspaceId(), PageQuery.first(10)))
                .extracting(v -> v.conversation().id())
                .containsExactlyInAnyOrder(ai.id(), waiting.id());
        assertThat(repository.findByWorkspaceIdAndStatus(tenant.workspaceId(), WAITING_FOR_HUMAN, PageQuery.first(10)))
                .extracting(v -> v.conversation().id())
                .containsExactly(waiting.id());
        assertThat(repository.findByWorkspaceIdAndStatus(tenant.workspaceId(), HUMAN_HANDLING, PageQuery.first(10)))
                .isEmpty();
    }

    /**
     * Two agents assume the same conversation from the same read, each in its own transaction and
     * persistence context. The second update is based on stale state and must be rejected.
     */
    @Test
    void rejectsUpdateBasedOnStaleReadFromIndependentTransactions() {
        Conversation created = waitingForHuman();

        // Each call runs in its own committed transaction with a fresh persistence context.
        VersionedConversation firstRead = reload(created);
        VersionedConversation secondRead = reload(created);
        assertThat(firstRead.conversation()).isNotSameAs(secondRead.conversation());

        firstRead.conversation().assignAgent(agentA, T0.plusSeconds(1));
        long newVersion = repository.update(firstRead.conversation(), firstRead.version());

        secondRead.conversation().assignAgent(agentB, T0.plusSeconds(2));
        assertThatThrownBy(() -> repository.update(secondRead.conversation(), secondRead.version()))
                .isExactlyInstanceOf(OptimisticLockingFailureException.class)
                .hasMessageContaining("expected version 0, stored version 1");

        VersionedConversation reloaded = reload(created);
        assertThat(newVersion).isEqualTo(1);
        assertThat(reloaded.version()).isEqualTo(1);
        assertThat(reloaded.conversation().status()).isEqualTo(HUMAN_HANDLING);
        assertThat(reloaded.conversation().assignedAgentId()).contains(agentA);
    }

    /**
     * Interleaved transactions: the outer one reads, a concurrent transaction commits an update,
     * then the outer one updates. The outer persistence context still holds version 0, so the
     * explicit check passes and the protection comes from Hibernate's versioned UPDATE.
     */
    @Test
    void rejectsConcurrentCommitBetweenReadAndFlush() {
        Conversation created = waitingForHuman();
        TransactionTemplate outer = new TransactionTemplate(transactionManager);
        TransactionTemplate concurrent = new TransactionTemplate(transactionManager);
        concurrent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> outer.executeWithoutResult(status -> {
            VersionedConversation outerRead = reload(created);

            concurrent.executeWithoutResult(inner -> {
                VersionedConversation innerRead = reload(created);
                innerRead.conversation().assignAgent(agentA, T0.plusSeconds(1));
                repository.update(innerRead.conversation(), innerRead.version());
            });

            outerRead.conversation().assignAgent(agentB, T0.plusSeconds(2));
            repository.update(outerRead.conversation(), outerRead.version());
        })).isInstanceOf(ObjectOptimisticLockingFailureException.class);

        assertThat(reload(created).conversation().assignedAgentId()).contains(agentA);
    }

    @Test
    void updateWithConflictingWorkspaceFails() {
        Conversation created = waitingForHuman();
        Tenant other = PersistenceFixtures.createTenant(workspaces, contacts, channels, T0);
        Conversation impostor = Conversation.restore(created.id(), other.workspaceId(), other.contact().id(),
                other.channel().id(), CLOSED, null, T0, T0.plusSeconds(1), T0.plusSeconds(1));

        assertThatThrownBy(() -> repository.update(impostor, 0)).isInstanceOf(AggregateNotFoundException.class);
        assertThat(reload(created).conversation().status()).isEqualTo(WAITING_FOR_HUMAN);
    }

    @Test
    void databaseRejectsHumanHandlingWithoutAgent() {
        assertThatThrownBy(() -> insertRaw("HUMAN_HANDLING", null, null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_conversations_agent_matches_status");
    }

    @Test
    void databaseRejectsAgentWhileWaitingForHuman() {
        assertThatThrownBy(() -> insertRaw("WAITING_FOR_HUMAN", agentA, null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_conversations_agent_matches_status");
    }

    @Test
    void databaseRejectsClosedAtOnOpenConversation() {
        assertThatThrownBy(() -> insertRaw("AI_HANDLING", null, T0))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_conversations_closed_at_matches_status");
    }

    @Test
    void databaseRejectsClosedConversationWithoutClosedAt() {
        assertThatThrownBy(() -> insertRaw("CLOSED", null, null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_conversations_closed_at_matches_status");
    }

    @Test
    void databaseAcceptsClosedConversationKeepingLastAgent() {
        assertThat(insertRaw("CLOSED", agentA, T0)).isEqualTo(1);
    }

    private int insertRaw(String status, UUID agent, Instant closedAt) {
        return jdbc.update("insert into conversations (id, workspace_id, contact_id, channel_id, status,"
                        + " assigned_agent_id, created_at, updated_at, closed_at, version)"
                        + " values (?, ?, ?, ?, ?, ?, ?, ?, ?, 0)",
                UUID.randomUUID(), tenant.workspaceId(), tenant.contact().id(), tenant.channel().id(), status, agent,
                java.sql.Timestamp.from(T0), java.sql.Timestamp.from(T0),
                closedAt == null ? null : java.sql.Timestamp.from(closedAt));
    }
}

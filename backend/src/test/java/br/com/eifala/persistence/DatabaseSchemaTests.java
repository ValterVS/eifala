package br.com.eifala.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.PersistenceIntegrationTest;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

/** Inspects the schema actually created by Flyway in PostgreSQL (catalog queries, not assumptions). */
@PersistenceIntegrationTest
class DatabaseSchemaTests {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Flyway flyway;

    @Test
    void appliesEveryMigrationInOrder() {
        MigrationInfo[] applied = flyway.info().applied();

        assertThat(applied).extracting(info -> info.getVersion().getVersion()).containsExactly("1", "2", "3", "4", "5");
        assertThat(applied).allSatisfy(info -> assertThat(info.getState().isApplied()).isTrue());
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    void createsOnlyTheExpectedTables() {
        List<String> tables = jdbc.queryForList("select table_name from information_schema.tables"
                + " where table_schema = 'public' and table_type = 'BASE TABLE' order by table_name", String.class);

        assertThat(tables).containsExactly("channels", "contacts", "conversations", "flyway_schema_history",
                "messages", "security_audit_events", "spring_session", "spring_session_attributes", "user_credentials", "users", "workspace_memberships", "workspaces");
    }

    @Test
    void declaresTheExpectedConstraints() {
        List<String> constraints = jdbc.queryForList("select conname from pg_constraint c"
                + " join pg_namespace n on n.oid = c.connamespace where n.nspname = 'public'", String.class);

        assertThat(constraints).contains(
                "pk_workspaces", "ck_workspaces_status", "ck_workspaces_updated_after_created",
                "pk_contacts", "uq_contacts_workspace_id_id", "fk_contacts_workspace",
                "pk_channels", "uq_channels_workspace_id_id", "fk_channels_workspace", "ck_channels_type",
                "pk_conversations", "uq_conversations_workspace_id_id", "uq_conversations_workspace_id_id_contact",
                "fk_conversations_contact", "fk_conversations_channel", "ck_conversations_agent_matches_status",
                "ck_conversations_closed_at_matches_status", "ck_conversations_closed_at_bounds",
                "pk_messages", "fk_messages_conversation", "fk_messages_contact_author",
                "ck_messages_direction_matches_author", "ck_messages_author_id_presence", "ck_messages_clock_skew",
                "pk_users", "uq_users_email", "ck_users_email_format", "ck_users_display_name_length",
                "pk_user_credentials", "fk_user_credentials_user", "ck_user_credentials_hash_format",
                "pk_workspace_memberships", "fk_workspace_memberships_workspace", "fk_workspace_memberships_user",
                "ck_workspace_memberships_role", "ck_workspace_memberships_status",
                "fk_conversations_assigned_agent", "fk_messages_human_agent_author");
    }

    @Test
    void compositeForeignKeysIncludeTheWorkspace() {
        List<String> definitions = jdbc.queryForList("select pg_get_constraintdef(oid) from pg_constraint"
                + " where conname in ('fk_conversations_contact', 'fk_conversations_channel', 'fk_messages_conversation',"
                + " 'fk_conversations_assigned_agent', 'fk_messages_human_agent_author')"
                + " order by conname", String.class);

        assertThat(definitions).containsExactly(
                "FOREIGN KEY (workspace_id, assigned_agent_id) REFERENCES workspace_memberships(workspace_id, user_id)",
                "FOREIGN KEY (workspace_id, channel_id) REFERENCES channels(workspace_id, id)",
                "FOREIGN KEY (workspace_id, contact_id) REFERENCES contacts(workspace_id, id)",
                "FOREIGN KEY (workspace_id, conversation_id) REFERENCES conversations(workspace_id, id)",
                "FOREIGN KEY (workspace_id, human_agent_author_id) REFERENCES workspace_memberships(workspace_id, user_id)");
    }

    /** The only cascade is Spring Session's own: deleting a session removes its attributes. */
    @Test
    void noForeignKeyCascadesDeletesOfBusinessData() {
        List<String> cascading = jdbc.queryForList(
                "select conname from pg_constraint where contype = 'f' and confdeltype = 'c'", String.class);

        assertThat(cascading).containsExactly("spring_session_attributes_fk");
    }

    @Test
    void createsTheIndexesUsedByRepositoryQueries() {
        List<String> indexes = jdbc.queryForList(
                "select indexname from pg_indexes where schemaname = 'public'", String.class);

        assertThat(indexes).contains("ix_contacts_workspace_created", "ix_channels_workspace_created",
                "ix_conversations_workspace_created", "ix_conversations_workspace_status_created",
                "ix_conversations_workspace_contact", "ix_conversations_workspace_channel",
                "ix_messages_workspace_conversation_occurred", "ix_workspace_memberships_user",
                "ix_security_audit_events_occurred", "ix_security_audit_events_user_occurred");
    }

    @Test
    void installsIntegrityTriggers() {
        List<String> triggers = jdbc.queryForList("select tgname from pg_trigger where not tgisinternal", String.class);

        assertThat(triggers).contains("tr_contacts_workspace_immutable", "tr_channels_workspace_immutable",
                "tr_conversations_workspace_immutable", "tr_messages_immutable",
                "tr_workspace_memberships_identity_immutable", "tr_security_audit_events_immutable");
    }

    /** Documents why the domain rejects U+0000: PostgreSQL text types cannot store it. */
    @Test
    void postgresqlTextCannotStoreTheNulCharacter() {
        assertThatThrownBy(() -> jdbc.queryForObject("select ?::text", String.class, "a" + (char) 0 + "b"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("0x00");
    }
}

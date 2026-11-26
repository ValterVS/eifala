package br.com.eifala.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.PersistenceIntegrationTest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Upgrades a database that already has V1 applied (and holds data) to the latest schema, in a schema
 * of its own inside the test PostgreSQL. Proves existing data is preserved, and that data violating the
 * new agent constraints stops the migration with an explicit message instead of being changed.
 */
@PersistenceIntegrationTest
class MigrationUpgradeTests {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbc;

    private String schema;

    @BeforeEach
    void createDatabaseAtVersion1() {
        schema = "upgrade_" + UUID.randomUUID().toString().replace("-", "");
        flyway(MigrationVersion.fromVersion("1")).migrate();
    }

    @AfterEach
    void dropSchema() {
        jdbc.execute("drop schema if exists " + schema + " cascade");
    }

    @Test
    void upgradesAVersion1DatabaseAndPreservesItsData() {
        Ids ids = insertVersion1Data(null);

        flyway(MigrationVersion.LATEST).migrate();

        assertThat(jdbc.queryForList("select version from " + schema + ".flyway_schema_history"
                + " where success and version is not null order by installed_rank", String.class))
                .startsWith("1", "2", "3")
                .doesNotHaveDuplicates();
        assertThat(count("workspaces where id = '" + ids.workspace + "'")).isEqualTo(1);
        assertThat(count("contacts where id = '" + ids.contact + "'")).isEqualTo(1);
        assertThat(count("conversations where id = '" + ids.conversation + "' and status = 'AI_HANDLING'"))
                .isEqualTo(1);
        assertThat(jdbc.queryForList("select content from " + schema + ".messages where conversation_id = ?",
                String.class, ids.conversation))
                .containsExactlyInAnyOrder("Olá, posso ajudar?", "Oi, quero um orçamento");
        assertThat(count("messages where human_agent_author_id is not null")).isZero();
    }

    @Test
    void stopsWithAnExplicitMessageWhenAgentsHaveNoMembershipAndChangesNothing() {
        UUID unknownAgent = UUID.randomUUID();
        Ids ids = insertVersion1Data(unknownAgent);

        assertThatThrownBy(() -> flyway(MigrationVersion.LATEST).migrate())
                .isInstanceOf(FlywayException.class)
                .hasMessageContaining("Cannot enforce agent membership: 1 conversation(s) and 1 message(s)");

        assertThat(jdbc.queryForObject("select assigned_agent_id from " + schema + ".conversations where id = ?",
                UUID.class, ids.conversation)).isEqualTo(unknownAgent);
        assertThat(count("messages where author_type = 'HUMAN_AGENT'")).isEqualTo(1);
        assertThat(jdbc.queryForList("select version from " + schema + ".flyway_schema_history where success and version is not null"
                + " order by installed_rank", String.class)).containsExactly("1", "2");
        assertThat(columnExists("messages", "human_agent_author_id")).isFalse();
    }

    private Flyway flyway(MigrationVersion target) {
        return Flyway.configure()
                .dataSource(dataSource)
                .schemas(schema)
                .defaultSchema(schema)
                .locations("classpath:db/migration")
                .target(target)
                .load();
    }

    private Ids insertVersion1Data(UUID agent) {
        Ids ids = new Ids(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        Timestamp at = Timestamp.from(T0);
        jdbc.update("insert into " + schema + ".workspaces values (?, 'Empresa', 'ACTIVE', ?, ?)",
                ids.workspace, at, at);
        jdbc.update("insert into " + schema + ".contacts (id, workspace_id, display_name, created_at, updated_at)"
                + " values (?, ?, 'Cliente', ?, ?)", ids.contact, ids.workspace, at, at);
        jdbc.update("insert into " + schema + ".channels values (?, ?, 'WhatsApp', 'WHATSAPP', 'ACTIVE', ?, ?)",
                ids.channel, ids.workspace, at, at);
        jdbc.update("insert into " + schema + ".conversations (id, workspace_id, contact_id, channel_id, status,"
                + " assigned_agent_id, created_at, updated_at, version) values (?, ?, ?, ?, ?, ?, ?, ?, 0)",
                ids.conversation, ids.workspace, ids.contact, ids.channel,
                agent == null ? "AI_HANDLING" : "HUMAN_HANDLING", agent, at, at);
        jdbc.update("insert into " + schema + ".messages (id, workspace_id, conversation_id, direction, author_type,"
                + " author_id, content, occurred_at, recorded_at) values (?, ?, ?, 'INBOUND', 'CONTACT', ?,"
                + " 'Oi, quero um orçamento', ?, ?)", UUID.randomUUID(), ids.workspace, ids.conversation,
                ids.contact, at, at);
        jdbc.update("insert into " + schema + ".messages (id, workspace_id, conversation_id, direction, author_type,"
                + " author_id, content, occurred_at, recorded_at) values (?, ?, ?, 'OUTBOUND', ?, ?,"
                + " 'Olá, posso ajudar?', ?, ?)", UUID.randomUUID(), ids.workspace, ids.conversation,
                agent == null ? "AI" : "HUMAN_AGENT", agent, at, at);
        return ids;
    }

    private int count(String fromAndWhere) {
        return jdbc.queryForObject("select count(*) from " + schema + "." + fromAndWhere, Integer.class);
    }

    private boolean columnExists(String table, String column) {
        List<String> columns = jdbc.queryForList("select column_name from information_schema.columns"
                + " where table_schema = ? and table_name = ?", String.class, schema, table);
        return columns.contains(column);
    }

    private record Ids(UUID workspace, UUID contact, UUID channel, UUID conversation) {
    }
}

package br.com.eifala.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.BrowserClient;
import br.com.eifala.SecurityIntegrationTest;
import br.com.eifala.identity.application.AccountProvisioning.AccountAlreadyExistsException;
import br.com.eifala.identity.application.AccountProvisioning.ProvisionedAccount;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SecurityIntegrationTest
class AccountProvisioningTests {

    @Autowired
    private AccountProvisioning provisioning;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MockMvc mvc;

    @Test
    void createsUserCredentialWorkspaceAndOwnerMembershipThatCanLogIn() throws Exception {
        String email = unique();
        String password = "frase longa de teste " + UUID.randomUUID();

        ProvisionedAccount account = provisioning.provisionOwner(email, "Responsável", "Clínica Nova", password);

        assertThat(jdbc.queryForObject("select role from workspace_memberships where workspace_id = ? and user_id = ?",
                String.class, account.workspaceId(), account.userId())).isEqualTo("OWNER");
        String hash = jdbc.queryForObject("select password_hash from user_credentials where user_id = ?", String.class,
                account.userId());
        assertThat(hash).startsWith("{argon2}$argon2id$").doesNotContain(password);

        BrowserClient browser = new BrowserClient(mvc);
        assertThat(browser.login(email, password).getStatus()).isEqualTo(200);
        assertThat(browser.get("/api/v1/workspaces/current").getContentAsString())
                .contains("Clínica Nova", "\"role\":\"OWNER\"");
    }

    @Test
    void runningAgainWithTheSameEmailChangesNothing() {
        String email = unique();
        ProvisionedAccount first = provisioning.provisionOwner(email, "Primeira", "Empresa 1", "senha-original-123");
        String originalHash = hashOf(first.userId());
        int workspacesBefore = count("workspaces");

        assertThatThrownBy(() -> provisioning.provisionOwner(email.toUpperCase(), "Segunda", "Empresa 2",
                "senha-diferente-456")).isInstanceOf(AccountAlreadyExistsException.class);

        assertThat(hashOf(first.userId())).isEqualTo(originalHash);
        assertThat(count("workspaces")).isEqualTo(workspacesBefore);
        assertThat(jdbc.queryForObject("select display_name from users where id = ?", String.class, first.userId()))
                .isEqualTo("Primeira");
    }

    @Test
    void invalidInputWritesNothing() {
        int usersBefore = count("users");
        int workspacesBefore = count("workspaces");

        assertThatThrownBy(() -> provisioning.provisionOwner(unique(), "Nome", "Empresa", "curta"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageNotContaining("curta");
        assertThatThrownBy(() -> provisioning.provisionOwner("sem-arroba", "Nome", "Empresa", "senha-valida-123"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> provisioning.provisionOwner(unique(), "Nome", " ", "senha-valida-123"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(count("users")).isEqualTo(usersBefore);
        assertThat(count("workspaces")).isEqualTo(workspacesBefore);
    }

    private String hashOf(UUID userId) {
        return jdbc.queryForObject("select password_hash from user_credentials where user_id = ?", String.class, userId);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private static String unique() {
        return "dono-" + UUID.randomUUID() + "@teste.eifala.local";
    }
}

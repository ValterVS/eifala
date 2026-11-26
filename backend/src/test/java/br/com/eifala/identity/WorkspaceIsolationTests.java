package br.com.eifala.identity;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.eifala.BrowserClient;
import br.com.eifala.SecurityFixtures;
import br.com.eifala.SecurityFixtures.Account;
import br.com.eifala.SecurityIntegrationTest;
import br.com.eifala.workspace.domain.WorkspaceRole;
import java.io.UnsupportedEncodingException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Multi-tenant isolation through real sessions and real PostgreSQL rows (no mocked security context):
 * two independent companies and users with every relevant kind of relation to them. Requests go
 * straight to the backend, so these tests also show that bypassing the BFF bypasses nothing.
 */
@SecurityIntegrationTest
class WorkspaceIsolationTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private SecurityFixtures fixtures;

    @Autowired
    private JdbcTemplate jdbc;

    private UUID workspaceA;
    private UUID workspaceB;
    private Account onlyA;
    private Account onlyB;
    private Account ownerOfAAgentOfB;
    private Account inactiveMembership;
    private Account inactiveUser;
    private UUID inactiveWorkspace;
    private Account memberOfInactiveWorkspace;

    @BeforeEach
    void createCompaniesAndPeople() {
        workspaceA = fixtures.createWorkspace("Empresa A");
        workspaceB = fixtures.createWorkspace("Empresa B");
        inactiveWorkspace = fixtures.createWorkspace("Empresa desativada");

        onlyA = fixtures.createAccount();
        fixtures.grant(workspaceA, onlyA, WorkspaceRole.AGENT);
        onlyB = fixtures.createAccount();
        fixtures.grant(workspaceB, onlyB, WorkspaceRole.OWNER);
        ownerOfAAgentOfB = fixtures.createAccount();
        fixtures.grant(workspaceA, ownerOfAAgentOfB, WorkspaceRole.OWNER);
        fixtures.grant(workspaceB, ownerOfAAgentOfB, WorkspaceRole.AGENT);
        inactiveMembership = fixtures.createAccount();
        fixtures.grant(workspaceA, inactiveMembership, WorkspaceRole.ADMIN);
        fixtures.deactivateMembership(workspaceA, inactiveMembership);
        inactiveUser = fixtures.createAccount();
        fixtures.grant(workspaceA, inactiveUser, WorkspaceRole.ADMIN);
        fixtures.deactivate(inactiveUser.id());
        memberOfInactiveWorkspace = fixtures.createAccount();
        fixtures.grant(inactiveWorkspace, memberOfInactiveWorkspace, WorkspaceRole.OWNER);
        fixtures.deactivateWorkspace(inactiveWorkspace);
    }

    // 1, 15
    @Test
    void userListsOnlyTheirAuthorizedWorkspacesAndTheSingleOneIsSelectedAtLogin() throws Exception {
        BrowserClient browser = loggedIn(onlyA);

        String workspaces = browser.get("/api/v1/auth/workspaces").getContentAsString();
        assertThat(workspaces).contains(workspaceA.toString()).doesNotContain(workspaceB.toString());

        MockHttpServletResponse current = browser.get("/api/v1/workspaces/current");
        assertThat(current.getStatus()).isEqualTo(200);
        assertThat(current.getContentAsString()).contains("\"id\":\"" + workspaceA + "\"", "\"name\":\"Empresa A\"",
                "\"role\":\"AGENT\"");
        assertThat(auditCount(onlyA, "WORKSPACE_SELECTED", workspaceA)).isEqualTo(1);
    }

    // 2
    @Test
    void userCanSelectTheirWorkspaceExplicitly() throws Exception {
        BrowserClient browser = loggedIn(onlyA);

        MockHttpServletResponse response = select(browser, workspaceA);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains(workspaceA.toString(), "WORKSPACE_VIEW");
    }

    // 3
    @Test
    void userCannotSelectAWorkspaceWithoutMembership() throws Exception {
        BrowserClient browser = loggedIn(onlyA);

        MockHttpServletResponse response = select(browser, workspaceB);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("workspace-access-denied").doesNotContain("Empresa B");
        assertThat(auditReason(onlyA, "WORKSPACE_ACCESS_DENIED", workspaceB)).containsExactly("NO_MEMBERSHIP");
        // The denied request changed nothing: the session still works on its own, re-authorized workspace.
        assertThat(browser.get("/api/v1/workspaces/current").getContentAsString())
                .contains(workspaceA.toString()).doesNotContain(workspaceB.toString());
    }

    @Test
    void unknownAndForeignWorkspacesAreIndistinguishable() throws Exception {
        BrowserClient browser = loggedIn(onlyA);

        String foreign = select(browser, workspaceB).getContentAsString();
        String unknown = select(browser, UUID.randomUUID()).getContentAsString();

        assertThat(unknown).isEqualTo(foreign);
    }

    // 4
    @Test
    void anotherUsersSessionCannotBeUsedByNamingTheirIdentifiers() throws Exception {
        BrowserClient userB = loggedIn(onlyB);

        MockHttpServletResponse response = userB.perform(userB.builder(HttpMethod.PUT, "/api/v1/auth/workspace",
                "{\"workspaceId\":\"" + workspaceA + "\",\"userId\":\"" + onlyA.id() + "\",\"role\":\"OWNER\"}", true)
                .header("X-User-Id", onlyA.id().toString()));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(userB.get("/api/v1/auth/me").getContentAsString()).contains(onlyB.id().toString())
                .doesNotContain(onlyA.id().toString());
    }

    // 5, 6
    @Test
    void workspaceIdInBodyQueryOrHeaderGrantsNothing() throws Exception {
        BrowserClient browser = loggedIn(onlyA);

        MockHttpServletResponse response = browser.perform(browser.builder(HttpMethod.GET,
                        "/api/v1/workspaces/current?workspaceId=" + workspaceB, "{\"workspaceId\":\"" + workspaceB + "\"}",
                        false)
                .header("X-Workspace-Id", workspaceB.toString())
                .header("X-Tenant-Id", workspaceB.toString()));

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains(workspaceA.toString()).doesNotContain(workspaceB.toString());
    }

    // 7
    @Test
    void memberOfTwoCompaniesHasTheRoleOfEachCompany() throws Exception {
        BrowserClient browser = loggedIn(ownerOfAAgentOfB);
        assertThat(browser.get("/api/v1/workspaces/current").getContentAsString()).contains("workspace-not-selected");
        assertThat(browser.get("/api/v1/auth/workspaces").getContentAsString())
                .contains(workspaceA.toString(), workspaceB.toString());

        select(browser, workspaceA);
        assertThat(browser.get("/api/v1/workspaces/current").getContentAsString())
                .contains("\"id\":\"" + workspaceA + "\"", "\"role\":\"OWNER\"");

        select(browser, workspaceB);
        assertThat(browser.get("/api/v1/workspaces/current").getContentAsString())
                .contains("\"id\":\"" + workspaceB + "\"", "\"role\":\"AGENT\"");
    }

    // 8
    @Test
    void inactiveMembershipCannotBeSelectedNorListed() throws Exception {
        BrowserClient browser = loggedIn(inactiveMembership);

        assertThat(browser.get("/api/v1/auth/workspaces").getContentAsString()).isEqualTo("[]");
        assertThat(select(browser, workspaceA).getStatus()).isEqualTo(403);
        assertThat(auditReason(inactiveMembership, "WORKSPACE_ACCESS_DENIED", workspaceA))
                .containsExactly("MEMBERSHIP_INACTIVE");
    }

    // 9
    @Test
    void deactivatingASelectedMembershipBlocksTheNextRequest() throws Exception {
        BrowserClient browser = loggedIn(onlyA);
        assertThat(browser.get("/api/v1/workspaces/current").getStatus()).isEqualTo(200);

        fixtures.deactivateMembership(workspaceA, onlyA);

        assertThat(browser.get("/api/v1/workspaces/current").getStatus()).isEqualTo(403);
        assertThat(browser.get("/api/v1/auth/me").getContentAsString()).contains("\"currentWorkspace\":null");
    }

    // 10
    @Test
    void deactivatingASelectedWorkspaceBlocksTheNextRequest() throws Exception {
        Account owner = fixtures.createAccount();
        UUID workspace = fixtures.createWorkspace("Será desativada");
        fixtures.grant(workspace, owner, WorkspaceRole.OWNER);
        BrowserClient browser = loggedIn(owner);
        assertThat(browser.get("/api/v1/workspaces/current").getStatus()).isEqualTo(200);

        fixtures.deactivateWorkspace(workspace);

        assertThat(browser.get("/api/v1/workspaces/current").getStatus()).isEqualTo(403);
        assertThat(auditReason(owner, "WORKSPACE_ACCESS_DENIED", workspace)).containsExactly("WORKSPACE_INACTIVE");
    }

    @Test
    void memberOfAnInactiveWorkspaceGetsNoOperationalAccess() throws Exception {
        BrowserClient browser = loggedIn(memberOfInactiveWorkspace);

        assertThat(browser.get("/api/v1/auth/workspaces").getContentAsString()).isEqualTo("[]");
        assertThat(browser.get("/api/v1/auth/me").getContentAsString()).contains("\"currentWorkspace\":null");
        assertThat(select(browser, inactiveWorkspace).getStatus()).isEqualTo(403);
        assertThat(browser.get("/api/v1/workspaces/current").getStatus()).isEqualTo(403);
    }

    // 11
    @Test
    void changingTheRoleTakesEffectOnTheNextRequest() throws Exception {
        BrowserClient browser = loggedIn(ownerOfAAgentOfB);
        select(browser, workspaceA);
        assertThat(browser.get("/api/v1/workspaces/current").getContentAsString()).contains("\"role\":\"OWNER\"");

        fixtures.changeRole(workspaceA, ownerOfAAgentOfB, WorkspaceRole.AGENT);

        assertThat(browser.get("/api/v1/workspaces/current").getContentAsString())
                .contains("\"role\":\"AGENT\"").doesNotContain("OWNER");
    }

    // 12
    @Test
    void agentReceivesNoAdministrativePermission() throws Exception {
        BrowserClient browser = loggedIn(onlyA);

        String current = browser.get("/api/v1/workspaces/current").getContentAsString();

        assertThat(current).contains("\"role\":\"AGENT\"", "\"permissions\":[\"WORKSPACE_VIEW\"]")
                .doesNotContain("MANAGE");
    }

    @Test
    void inactiveUserCannotLogInNorUseAnyWorkspace() {
        assertThat(new BrowserClient(mvc).login(inactiveUser.email(), inactiveUser.password()).getStatus())
                .isEqualTo(401);
    }

    // 13
    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        BrowserClient anonymous = new BrowserClient(mvc);
        anonymous.fetchCsrfToken();

        assertThat(anonymous.get("/api/v1/workspaces/current").getStatus()).isEqualTo(401);
        assertThat(anonymous.get("/api/v1/auth/workspaces").getStatus()).isEqualTo(401);
        assertThat(select(anonymous, workspaceA).getStatus()).isEqualTo(401);
    }

    // 14
    @Test
    void directBackendRequestsWithoutCsrfOrSessionCannotChangeTheSelection() {
        BrowserClient browser = loggedIn(ownerOfAAgentOfB);
        select(browser, workspaceA);

        MockHttpServletResponse withoutCsrf = browser.send(HttpMethod.PUT, "/api/v1/auth/workspace",
                "{\"workspaceId\":\"" + workspaceB + "\"}", false);

        assertThat(withoutCsrf.getStatus()).isEqualTo(403);
        assertThat(contentOf(browser.get("/api/v1/workspaces/current"))).contains(workspaceA.toString());
    }

    @Test
    void invalidSelectionPayloadIsA400() {
        BrowserClient browser = loggedIn(onlyA);

        assertThat(browser.put("/api/v1/auth/workspace", "{\"workspaceId\":\"nao-e-uuid\"}").getStatus())
                .isEqualTo(400);
        assertThat(browser.put("/api/v1/auth/workspace", "{}").getStatus()).isEqualTo(400);
    }

    // --- Explicit workspace in the path: GET /api/v1/workspaces/{workspaceId} ----------------------------

    /** Two tabs share one session: what one tab selects must never redirect the other tab's requests. */
    @Test
    void explicitWorkspaceIgnoresTheWorkspaceSelectedInAnotherTab() throws Exception {
        BrowserClient browser = loggedIn(ownerOfAAgentOfB);
        select(browser, workspaceA); // tab 1 works on A
        select(browser, workspaceB); // tab 2 switches the session to B

        String tabOne = browser.get("/api/v1/workspaces/" + workspaceA).getContentAsString();

        assertThat(tabOne).contains("\"id\":\"" + workspaceA + "\"", "\"role\":\"OWNER\"")
                .doesNotContain(workspaceB.toString());
        // Reading A explicitly did not change the session's selection either.
        assertThat(browser.get("/api/v1/workspaces/current").getContentAsString())
                .contains("\"id\":\"" + workspaceB + "\"", "\"role\":\"AGENT\"");
    }

    @Test
    void explicitWorkspaceWorksWithoutAnySelection() throws Exception {
        BrowserClient browser = loggedIn(ownerOfAAgentOfB);

        MockHttpServletResponse response = browser.get("/api/v1/workspaces/" + workspaceB);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("\"id\":\"" + workspaceB + "\"", "\"name\":\"Empresa B\"");
        assertThat(browser.get("/api/v1/workspaces/current").getContentAsString()).contains("workspace-not-selected");
    }

    @Test
    void explicitForeignOrUnknownWorkspaceIsDeniedIdenticallyAndAudited() throws Exception {
        BrowserClient browser = loggedIn(onlyA);

        MockHttpServletResponse foreign = browser.get("/api/v1/workspaces/" + workspaceB);
        MockHttpServletResponse unknown = browser.get("/api/v1/workspaces/" + UUID.randomUUID());

        assertThat(foreign.getStatus()).isEqualTo(403);
        assertThat(foreign.getContentAsString()).contains("workspace-access-denied").doesNotContain("Empresa B")
                .isEqualTo(unknown.getContentAsString());
        assertThat(auditReason(onlyA, "WORKSPACE_ACCESS_DENIED", workspaceB)).containsExactly("NO_MEMBERSHIP");
        // The denial did not touch the session's own, still valid selection.
        assertThat(browser.get("/api/v1/workspaces/current").getStatus()).isEqualTo(200);
    }

    @Test
    void explicitWorkspaceInThePathWinsOverIdsInQueryBodyOrHeaders() throws Exception {
        BrowserClient browser = loggedIn(ownerOfAAgentOfB);

        MockHttpServletResponse response = browser.perform(browser.builder(HttpMethod.GET,
                        "/api/v1/workspaces/" + workspaceA + "?workspaceId=" + workspaceB,
                        "{\"workspaceId\":\"" + workspaceB + "\"}", false)
                .header("X-Workspace-Id", workspaceB.toString()));

        assertThat(response.getContentAsString()).contains("\"id\":\"" + workspaceA + "\"")
                .doesNotContain(workspaceB.toString());
    }

    @Test
    void revokingAccessBlocksTheExplicitWorkspaceOnTheNextRequest() throws Exception {
        BrowserClient browser = loggedIn(ownerOfAAgentOfB);
        assertThat(browser.get("/api/v1/workspaces/" + workspaceA).getStatus()).isEqualTo(200);

        fixtures.changeRole(workspaceA, ownerOfAAgentOfB, WorkspaceRole.ADMIN);
        assertThat(browser.get("/api/v1/workspaces/" + workspaceA).getContentAsString()).contains("\"role\":\"ADMIN\"");

        fixtures.deactivateMembership(workspaceA, ownerOfAAgentOfB);
        assertThat(browser.get("/api/v1/workspaces/" + workspaceA).getStatus()).isEqualTo(403);
        assertThat(auditReason(ownerOfAAgentOfB, "WORKSPACE_ACCESS_DENIED", workspaceA))
                .containsExactly("MEMBERSHIP_INACTIVE");
        // The other company is unaffected.
        assertThat(browser.get("/api/v1/workspaces/" + workspaceB).getStatus()).isEqualTo(200);
    }

    @Test
    void explicitInactiveWorkspaceOrInactiveMembershipIsDenied() throws Exception {
        assertThat(loggedIn(memberOfInactiveWorkspace).get("/api/v1/workspaces/" + inactiveWorkspace).getStatus())
                .isEqualTo(403);
        assertThat(loggedIn(inactiveMembership).get("/api/v1/workspaces/" + workspaceA).getStatus()).isEqualTo(403);
    }

    @Test
    void explicitWorkspaceRequiresAuthenticationAndAValidIdentifier() throws Exception {
        BrowserClient anonymous = new BrowserClient(mvc);
        assertThat(anonymous.get("/api/v1/workspaces/" + workspaceA).getStatus()).isEqualTo(401);

        MockHttpServletResponse invalid = loggedIn(onlyA).get("/api/v1/workspaces/nao-e-uuid");
        assertThat(invalid.getStatus()).isEqualTo(400);
        assertThat(invalid.getContentAsString()).contains("invalid-input").doesNotContain("nao-e-uuid");
    }

    private BrowserClient loggedIn(Account account) {
        BrowserClient browser = new BrowserClient(mvc);
        assertThat(browser.login(account.email(), account.password()).getStatus()).isEqualTo(200);
        return browser;
    }

    private static MockHttpServletResponse select(BrowserClient browser, UUID workspaceId) {
        return browser.put("/api/v1/auth/workspace", "{\"workspaceId\":\"" + workspaceId + "\"}");
    }

    private int auditCount(Account account, String type, UUID workspaceId) {
        return jdbc.queryForObject("select count(*) from security_audit_events where user_id = ? and event_type = ?"
                + " and workspace_id = ?", Integer.class, account.id(), type, workspaceId);
    }

    private List<String> auditReason(Account account, String type, UUID workspaceId) {
        return jdbc.queryForList("select reason from security_audit_events where user_id = ? and event_type = ?"
                + " and workspace_id = ?", String.class, account.id(), type, workspaceId);
    }

    private static String contentOf(MockHttpServletResponse response) {
        try {
            return response.getContentAsString();
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}

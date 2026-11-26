package br.com.eifala.e2e;

import br.com.eifala.identity.application.port.CredentialRepository;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.identity.domain.EmailAddress;
import br.com.eifala.identity.domain.PasswordCredential;
import br.com.eifala.identity.domain.PasswordPolicy;
import br.com.eifala.identity.domain.User;
import br.com.eifala.workspace.application.port.WorkspaceMembershipRepository;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.Workspace;
import br.com.eifala.workspace.domain.WorkspaceMembership;
import br.com.eifala.workspace.domain.WorkspaceRole;
import java.time.Instant;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Test-only data for the Playwright end-to-end tests (web/e2e). Lives in the test sources, so it never
 * ships with the application, and runs only with the {@code e2e} profile, which is used exclusively with
 * {@code spring-boot:test-run} against a throwaway Testcontainers PostgreSQL.
 *
 * <p>The password is not in the code base: the test runner generates a random one per run and passes it
 * in the {@code EIFALA_E2E_PASSWORD} environment variable.
 */
@Component
@Profile("e2e")
class EndToEndSeed implements ApplicationRunner {

    static final String DOMAIN = "@e2e.eifala.test";

    private final UserRepository users;
    private final CredentialRepository credentials;
    private final PasswordEncoder passwordEncoder;
    private final WorkspaceRepository workspaces;
    private final WorkspaceMembershipRepository memberships;

    EndToEndSeed(UserRepository users, CredentialRepository credentials, PasswordEncoder passwordEncoder,
            WorkspaceRepository workspaces, WorkspaceMembershipRepository memberships) {
        this.users = users;
        this.credentials = credentials;
        this.passwordEncoder = passwordEncoder;
        this.workspaces = workspaces;
        this.memberships = memberships;
    }

    @Override
    public void run(ApplicationArguments args) {
        String password = PasswordPolicy.requireAcceptable(System.getenv("EIFALA_E2E_PASSWORD"));
        String hash = passwordEncoder.encode(password);
        Instant now = Instant.now();

        UUID aurora = workspace("Clínica Aurora", now);
        UUID boaVista = workspace("Oficina Boa Vista", now);

        member(user("atendente", "Bruna Atendente", hash, now), aurora, WorkspaceRole.AGENT, now);
        UUID multi = user("multi", "Carla Gestora", hash, now);
        member(multi, aurora, WorkspaceRole.OWNER, now);
        member(multi, boaVista, WorkspaceRole.AGENT, now);
        user("sem-empresa", "Davi Sem Empresa", hash, now);
        // Long names, to check truncation and wrapping in every layout.
        UUID longNameA = workspace("Associação Comunitária de Desenvolvimento Sustentável do Vale do Jequitinhonha", now);
        UUID longNameB = workspace("Cooperativa Regional de Produtores Rurais e Agroindustriais do Sertão Central", now);
        UUID longNames = user("nome-longo-para-verificar-quebra-de-texto", "Maria Aparecida dos Santos Albuquerque Cavalcanti", hash, now);
        member(longNames, longNameA, WorkspaceRole.ADMIN, now);
        member(longNames, longNameB, WorkspaceRole.AGENT, now);
        // One account per Playwright project, so the rate-limit scenario runs independently on each.
        member(user("limite-desktop", "Elisa Limite", hash, now), boaVista, WorkspaceRole.AGENT, now);
        member(user("limite-mobile", "Elisa Limite", hash, now), boaVista, WorkspaceRole.AGENT, now);
    }

    private UUID workspace(String name, Instant now) {
        Workspace workspace = Workspace.create(UUID.randomUUID(), name, now);
        workspaces.create(workspace);
        return workspace.id();
    }

    private UUID user(String localPart, String displayName, String hash, Instant now) {
        User user = User.create(UUID.randomUUID(), EmailAddress.of(localPart + DOMAIN), displayName, now);
        users.create(user);
        credentials.create(PasswordCredential.create(user.id(), hash, now));
        return user.id();
    }

    private void member(UUID userId, UUID workspaceId, WorkspaceRole role, Instant now) {
        memberships.create(WorkspaceMembership.grant(workspaceId, userId, role, now));
    }
}

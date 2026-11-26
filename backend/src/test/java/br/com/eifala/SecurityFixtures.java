package br.com.eifala;

import br.com.eifala.identity.application.port.CredentialRepository;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.identity.domain.EmailAddress;
import br.com.eifala.identity.domain.PasswordCredential;
import br.com.eifala.identity.domain.User;
import br.com.eifala.workspace.application.port.WorkspaceMembershipRepository;
import br.com.eifala.workspace.application.port.WorkspaceRepository;
import br.com.eifala.workspace.domain.Workspace;
import br.com.eifala.workspace.domain.WorkspaceMembership;
import br.com.eifala.workspace.domain.WorkspaceRole;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Creates test-only accounts with random e-mails and random passwords, hashed by the real password
 * encoder, plus workspaces and memberships through the real repositories. No credential is fixed in
 * the code base.
 */
public class SecurityFixtures {

    private final UserRepository users;
    private final CredentialRepository credentials;
    private final PasswordEncoder passwordEncoder;
    private final WorkspaceRepository workspaces;
    private final WorkspaceMembershipRepository memberships;

    public SecurityFixtures(UserRepository users, CredentialRepository credentials, PasswordEncoder passwordEncoder,
            WorkspaceRepository workspaces, WorkspaceMembershipRepository memberships) {
        this.users = users;
        this.credentials = credentials;
        this.passwordEncoder = passwordEncoder;
        this.workspaces = workspaces;
        this.memberships = memberships;
    }

    public record Account(UUID id, String email, String password) {
    }

    public Account createAccount() {
        UUID id = UUID.randomUUID();
        String email = "pessoa-" + id + "@teste.eifala.local";
        String password = "senha-" + UUID.randomUUID();
        Instant now = Instant.now();
        users.create(User.create(id, EmailAddress.of(email), "Pessoa " + id.toString().substring(0, 8), now));
        credentials.create(PasswordCredential.create(id, passwordEncoder.encode(password), now));
        return new Account(id, email, password);
    }

    public void deactivate(UUID userId) {
        User user = users.findById(userId).orElseThrow();
        user.deactivate(Instant.now());
        users.update(user);
    }

    public UUID createWorkspace(String name) {
        Workspace workspace = Workspace.create(UUID.randomUUID(), name, Instant.now());
        workspaces.create(workspace);
        return workspace.id();
    }

    public void deactivateWorkspace(UUID workspaceId) {
        Workspace workspace = workspaces.findById(workspaceId).orElseThrow();
        workspace.deactivate(Instant.now());
        workspaces.update(workspace);
    }

    public void grant(UUID workspaceId, Account account, WorkspaceRole role) {
        memberships.create(WorkspaceMembership.grant(workspaceId, account.id(), role, Instant.now()));
    }

    public void changeRole(UUID workspaceId, Account account, WorkspaceRole role) {
        WorkspaceMembership membership = memberships.findByWorkspaceIdAndUserId(workspaceId, account.id()).orElseThrow();
        membership.changeRole(role, Instant.now());
        memberships.update(membership);
    }

    public void deactivateMembership(UUID workspaceId, Account account) {
        WorkspaceMembership membership = memberships.findByWorkspaceIdAndUserId(workspaceId, account.id()).orElseThrow();
        membership.deactivate(Instant.now());
        memberships.update(membership);
    }
}

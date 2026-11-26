package br.com.eifala.identity.application;

import br.com.eifala.identity.application.port.CredentialRepository;
import br.com.eifala.identity.application.port.PasswordHasher;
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
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Initial provisioning: creates a user, its password credential, a workspace and an OWNER membership
 * in one transaction (all or nothing). Used by the local administrative command; never exposed over
 * HTTP. An existing e-mail is refused: nothing is overwritten, re-run or "upserted".
 */
@Service
public class AccountProvisioning {

    private final UserRepository users;
    private final CredentialRepository credentials;
    private final PasswordHasher passwordHasher;
    private final WorkspaceRepository workspaces;
    private final WorkspaceMembershipRepository memberships;
    private final Clock clock;

    public AccountProvisioning(UserRepository users, CredentialRepository credentials, PasswordHasher passwordHasher,
            WorkspaceRepository workspaces, WorkspaceMembershipRepository memberships, Clock clock) {
        this.users = users;
        this.credentials = credentials;
        this.passwordHasher = passwordHasher;
        this.workspaces = workspaces;
        this.memberships = memberships;
        this.clock = clock;
    }

    public record ProvisionedAccount(UUID userId, UUID workspaceId) {
    }

    /**
     * @throws IllegalArgumentException when any input is invalid (nothing is written)
     * @throws AccountAlreadyExistsException when the e-mail is already registered (nothing is written)
     */
    @Transactional
    public ProvisionedAccount provisionOwner(String email, String displayName, String workspaceName,
            String password) {
        Instant now = clock.instant();
        EmailAddress address = EmailAddress.of(email);
        String acceptedPassword = PasswordPolicy.requireAcceptable(password);
        User user = User.create(UUID.randomUUID(), address, displayName, now);
        Workspace workspace = Workspace.create(UUID.randomUUID(), workspaceName, now);

        if (users.findByEmail(address).isPresent()) {
            throw new AccountAlreadyExistsException();
        }
        users.create(user);
        credentials.create(PasswordCredential.create(user.id(), passwordHasher.hash(acceptedPassword), now));
        workspaces.create(workspace);
        memberships.create(WorkspaceMembership.grant(workspace.id(), user.id(), WorkspaceRole.OWNER, now));
        return new ProvisionedAccount(user.id(), workspace.id());
    }

    /** The e-mail address already belongs to a user. */
    public static class AccountAlreadyExistsException extends RuntimeException {

        public AccountAlreadyExistsException() {
            super("A user with this e-mail already exists; nothing was changed");
        }
    }
}

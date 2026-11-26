package br.com.eifala;

import br.com.eifala.identity.application.port.CredentialRepository;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.identity.domain.EmailAddress;
import br.com.eifala.identity.domain.PasswordCredential;
import br.com.eifala.identity.domain.User;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Creates test-only accounts with random e-mails and random passwords, hashed by the real password
 * encoder. No credential is fixed in the code base.
 */
public class SecurityFixtures {

    private final UserRepository users;
    private final CredentialRepository credentials;
    private final PasswordEncoder passwordEncoder;

    public SecurityFixtures(UserRepository users, CredentialRepository credentials, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.credentials = credentials;
        this.passwordEncoder = passwordEncoder;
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
}

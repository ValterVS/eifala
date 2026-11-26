package br.com.eifala.identity.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.PersistenceIntegrationTest;
import br.com.eifala.identity.application.port.CredentialRepository;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.identity.domain.EmailAddress;
import br.com.eifala.identity.domain.PasswordCredential;
import br.com.eifala.identity.domain.User;
import br.com.eifala.identity.domain.UserStatus;
import br.com.eifala.shared.application.AggregateNotFoundException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@PersistenceIntegrationTest
class UserRepositoryAdapterTests {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00.123456789Z");
    private static final String HASH = "{argon2}$argon2id$v=19$m=19456,t=2,p=1$c2FsdA$aGFzaA";

    @Autowired
    private UserRepository users;

    @Autowired
    private CredentialRepository credentials;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void persistsAndRetrievesUserById() {
        User user = newUser("Ana.Souza@Empresa.com");

        users.create(user);

        User found = users.findById(user.id()).orElseThrow();
        assertThat(found.email().value()).isEqualTo("ana.souza@empresa.com");
        assertThat(found.displayName()).isEqualTo("Ana Souza");
        assertThat(found.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(found.createdAt()).isEqualTo(Instant.parse("2026-01-10T12:00:00.123456Z"));
    }

    @Test
    void findsByNormalizedEmailWhateverTheSubmittedCase() {
        User user = newUser("Marcos@Exemplo.com.br");
        users.create(user);

        assertThat(users.findByEmail(EmailAddress.of("  MARCOS@exemplo.COM.BR "))).contains(user);
        assertThat(users.findByEmail(EmailAddress.of("outro@exemplo.com.br"))).isEmpty();
    }

    @Test
    void duplicateEmailIsRejectedWithoutOverwritingTheExistingUser() {
        String email = unique("duplicado");
        User original = newUser(email);
        users.create(original);

        User impostor = User.create(UUID.randomUUID(), EmailAddress.of(email.toUpperCase()), "Impostor", T0);
        assertThatThrownBy(() -> users.create(impostor)).isInstanceOf(DataIntegrityViolationException.class);

        assertThat(users.findByEmail(EmailAddress.of(email)).orElseThrow().id()).isEqualTo(original.id());
        assertThat(users.findById(impostor.id())).isEmpty();
    }

    @Test
    void concurrentCreationWithTheSameEmailKeepsExactlyOneUser() throws Exception {
        String email = unique("concorrente");
        int attempts = 8;
        CountDownLatch start = new CountDownLatch(1);
        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (int i = 0; i < attempts; i++) {
            tasks.add(() -> {
                start.await();
                try {
                    users.create(newUser(email));
                    return true;
                } catch (DataIntegrityViolationException expected) {
                    return false;
                }
            });
        }
        ExecutorService executor = Executors.newFixedThreadPool(attempts);
        try {
            List<Future<Boolean>> results = tasks.stream().map(executor::submit).toList();
            start.countDown();
            long created = 0;
            for (Future<Boolean> result : results) {
                created += result.get() ? 1 : 0;
            }
            assertThat(created).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
        assertThat(jdbc.queryForObject("select count(*) from users where email = ?", Integer.class, email))
                .isEqualTo(1);
    }

    @Test
    void updatesDisplayNameAndStatusButNeverTheEmail() {
        User user = newUser(unique("status"));
        users.create(user);

        user.rename("Ana S.", T0.plusSeconds(5));
        user.deactivate(T0.plusSeconds(10));
        users.update(user);

        User found = users.findById(user.id()).orElseThrow();
        assertThat(found.displayName()).isEqualTo("Ana S.");
        assertThat(found.status()).isEqualTo(UserStatus.INACTIVE);
        assertThat(found.email()).isEqualTo(user.email());
    }

    @Test
    void updateOfUnknownUserFails() {
        assertThatThrownBy(() -> users.update(newUser(unique("fantasma"))))
                .isInstanceOf(AggregateNotFoundException.class);
    }

    @Test
    void databaseRejectsEmailsThatAreNotNormalized() {
        assertThatThrownBy(() -> insertRawUser("Maiusculo@Exemplo.com", "Nome"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_users_email_format");
        assertThatThrownBy(() -> insertRawUser("sem-arroba.exemplo.com", "Nome"))
                .hasMessageContaining("ck_users_email_format");
        assertThatThrownBy(() -> insertRawUser("com espaco@exemplo.com", "Nome"))
                .hasMessageContaining("ck_users_email_format");
    }

    @Test
    void databaseEnforcesTheSameDisplayNameLimitAsTheDomain() {
        String emoji = "😀";
        insertRawUser(unique("limite"), emoji.repeat(100));

        assertThatThrownBy(() -> insertRawUser(unique("limite"), "a".repeat(101)))
                .hasMessageContaining("ck_users_display_name_length");
        assertThatThrownBy(() -> insertRawUser(unique("limite"), "   "))
                .hasMessageContaining("ck_users_display_name_not_blank");
    }

    @Test
    void storesAndReadsTheCredentialSeparately() {
        User user = newUser(unique("credencial"));
        users.create(user);

        credentials.create(PasswordCredential.create(user.id(), HASH, T0));

        PasswordCredential found = credentials.findByUserId(user.id()).orElseThrow();
        assertThat(found.passwordHash()).isEqualTo(HASH);
        assertThat(found.toString()).doesNotContain("argon2");
        assertThat(credentials.findByUserId(UUID.randomUUID())).isEmpty();
    }

    @Test
    void credentialsCannotBeOverwrittenOrStoredForUnknownUsers() {
        User user = newUser(unique("credencial-dupla"));
        users.create(user);
        credentials.create(PasswordCredential.create(user.id(), HASH, T0));

        assertThatThrownBy(() -> credentials.create(PasswordCredential.create(user.id(), "{noop}outra", T0)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(credentials.findByUserId(user.id()).orElseThrow().passwordHash()).isEqualTo(HASH);

        assertThatThrownBy(() -> credentials.create(PasswordCredential.create(UUID.randomUUID(), HASH, T0)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRequiresSelfDescribingHashes() {
        User user = newUser(unique("hash"));
        users.create(user);

        assertThatThrownBy(() -> jdbc.update("insert into user_credentials (user_id, password_hash, created_at,"
                + " updated_at) values (?, ?, ?, ?)", user.id(), "texto-sem-algoritmo", Timestamp.from(T0),
                Timestamp.from(T0)))
                .hasMessageContaining("ck_user_credentials_hash_format");
    }

    private void insertRawUser(String email, String displayName) {
        jdbc.update("insert into users (id, email, display_name, status, created_at, updated_at)"
                + " values (?, ?, ?, 'ACTIVE', ?, ?)", UUID.randomUUID(), email, displayName, Timestamp.from(T0),
                Timestamp.from(T0));
    }

    private static User newUser(String email) {
        return User.create(UUID.randomUUID(), EmailAddress.of(email), "Ana Souza", T0);
    }

    private static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@exemplo.com";
    }
}

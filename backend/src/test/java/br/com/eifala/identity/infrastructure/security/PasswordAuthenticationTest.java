package br.com.eifala.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.eifala.identity.application.port.CredentialRepository;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.identity.domain.EmailAddress;
import br.com.eifala.identity.domain.PasswordCredential;
import br.com.eifala.identity.domain.User;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Unit tests of the authentication manager and password encoder exactly as configured, without Spring:
 * Argon2id hashes, Unicode normalization, and the same hashing work for every kind of failure.
 */
class PasswordAuthenticationTest {

    private static final Instant T0 = Instant.parse("2026-01-10T12:00:00Z");
    private static final String PASSWORD = "cavalo correto bateria grampo";

    private final SecurityConfiguration configuration = new SecurityConfiguration();
    private final PasswordEncoder realEncoder = configuration.passwordEncoder();
    private final AtomicInteger verifications = new AtomicInteger();
    private final Map<UUID, User> users = new HashMap<>();
    private final Map<UUID, PasswordCredential> credentials = new HashMap<>();
    private AuthenticationManager manager;

    @BeforeEach
    void setUp() {
        PasswordEncoder countingEncoder = new PasswordEncoder() {
            @Override
            public String encode(CharSequence rawPassword) {
                return realEncoder.encode(rawPassword);
            }

            @Override
            public boolean matches(CharSequence rawPassword, String encodedPassword) {
                verifications.incrementAndGet();
                return realEncoder.matches(rawPassword, encodedPassword);
            }
        };
        manager = configuration.authenticationManager(
                new AccountUserDetailsService(new InMemoryUsers(), new InMemoryCredentials()), countingEncoder);
    }

    @Test
    void storesArgon2idHashesThatNameTheirSchemeAndParameters() {
        String hash = realEncoder.encode(PASSWORD);

        assertThat(hash).startsWith("{argon2}$argon2id$v=19$m=19456,t=2,p=1$").doesNotContain(PASSWORD);
        assertThat(realEncoder.encode(PASSWORD)).isNotEqualTo(hash); // random salt
        assertThat(realEncoder.matches(PASSWORD, hash)).isTrue();
        assertThat(realEncoder.matches("cavalo correto bateria grampO", hash)).isFalse();
    }

    @Test
    void longPasswordsAreNeverTruncated() {
        String longPassword = "a".repeat(127) + "b";
        String hash = realEncoder.encode(longPassword);

        assertThat(realEncoder.matches("a".repeat(127) + "c", hash)).isFalse();
        assertThat(realEncoder.matches("a".repeat(127), hash)).isFalse();
    }

    @Test
    void equivalentUnicodeFormsOfThePasswordMatch() {
        String hash = realEncoder.encode("senha-forte-ção-2026");

        assertThat(realEncoder.matches("senha-forte-ção-2026", hash)).isTrue();
    }

    @Test
    void authenticatesActiveUser() {
        User user = createUser(true);

        Authentication result = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                "  " + user.email().value().toUpperCase() + " ", PASSWORD));

        assertThat(((AccountUserDetails) result.getPrincipal()).userId()).isEqualTo(user.id());
        assertThat(result.getCredentials()).isNull();
    }

    @Test
    void unknownAccountsStillCostAPasswordVerification() {
        assertThatThrownBy(() -> manager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("ninguem@exemplo.com", PASSWORD)))
                .isInstanceOf(BadCredentialsException.class);

        assertThat(verifications).hasValue(1);
    }

    @Test
    void inactiveAccountsAreRejectedOnlyAfterThePasswordIsVerified() {
        User user = createUser(false);

        assertThatThrownBy(() -> manager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(user.email().value(), PASSWORD)))
                .isInstanceOf(DisabledException.class);
        assertThat(verifications).hasValue(1);

        assertThatThrownBy(() -> manager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(user.email().value(), "outra-senha-qualquer")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void malformedEmailIsTreatedAsAnUnknownAccount() {
        assertThatThrownBy(() -> manager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("sem arroba", PASSWORD)))
                .isInstanceOf(BadCredentialsException.class);
        assertThat(verifications).hasValue(1);
    }

    private User createUser(boolean active) {
        UUID id = UUID.randomUUID();
        User user = User.create(id, EmailAddress.of("pessoa-" + id + "@exemplo.com"), "Pessoa", T0);
        if (!active) {
            user.deactivate(T0);
        }
        users.put(id, user);
        credentials.put(id, PasswordCredential.create(id, realEncoder.encode(PASSWORD), T0));
        return user;
    }

    private final class InMemoryUsers implements UserRepository {

        @Override
        public void create(User user) {
            users.put(user.id(), user);
        }

        @Override
        public Optional<User> findById(UUID id) {
            return Optional.ofNullable(users.get(id));
        }

        @Override
        public Optional<User> findByEmail(EmailAddress email) {
            return users.values().stream().filter(user -> user.email().equals(email)).findFirst();
        }

        @Override
        public void update(User user) {
            users.put(user.id(), user);
        }
    }

    private final class InMemoryCredentials implements CredentialRepository {

        @Override
        public void create(PasswordCredential credential) {
            credentials.put(credential.userId(), credential);
        }

        @Override
        public Optional<PasswordCredential> findByUserId(UUID userId) {
            return Optional.ofNullable(credentials.get(userId));
        }
    }
}

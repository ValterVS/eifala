package br.com.eifala.identity.infrastructure.security;

import br.com.eifala.identity.application.port.PasswordHasher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** {@link PasswordHasher} backed by the configured Spring Security {@link PasswordEncoder} (Argon2id). */
@Component
class SpringPasswordHasher implements PasswordHasher {

    private final PasswordEncoder passwordEncoder;

    SpringPasswordHasher(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public String hash(String password) {
        return passwordEncoder.encode(password);
    }
}

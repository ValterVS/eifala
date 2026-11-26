package br.com.eifala.identity.infrastructure.security;

import br.com.eifala.identity.domain.PasswordPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Applies {@link PasswordPolicy#normalize} (Unicode NFKC) before every hash and every verification, so
 * that equivalent Unicode forms of the same password always match. Hashing itself is delegated.
 */
final class NormalizingPasswordEncoder implements PasswordEncoder {

    private final PasswordEncoder delegate;

    NormalizingPasswordEncoder(PasswordEncoder delegate) {
        this.delegate = delegate;
    }

    @Override
    public String encode(CharSequence rawPassword) {
        return delegate.encode(PasswordPolicy.normalize(rawPassword.toString()));
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        return delegate.matches(PasswordPolicy.normalize(rawPassword.toString()), encodedPassword);
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
        return delegate.upgradeEncoding(encodedPassword);
    }
}

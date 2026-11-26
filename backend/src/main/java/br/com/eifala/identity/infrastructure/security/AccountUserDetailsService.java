package br.com.eifala.identity.infrastructure.security;

import br.com.eifala.identity.application.port.CredentialRepository;
import br.com.eifala.identity.application.port.UserRepository;
import br.com.eifala.identity.domain.EmailAddress;
import br.com.eifala.identity.domain.PasswordCredential;
import br.com.eifala.identity.domain.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

/**
 * Loads accounts for Spring Security's {@link org.springframework.security.authentication.dao.DaoAuthenticationProvider}.
 * An unparseable e-mail, an unknown user and a user without a password credential are all reported as
 * "not found", which the provider turns into the same generic failure (after hashing a dummy password, so
 * the response time does not reveal whether the account exists).
 */
@Component
class AccountUserDetailsService implements UserDetailsService {

    private final UserRepository users;
    private final CredentialRepository credentials;

    AccountUserDetailsService(UserRepository users, CredentialRepository credentials) {
        this.users = users;
        this.credentials = credentials;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        EmailAddress email;
        try {
            email = EmailAddress.of(username);
        } catch (IllegalArgumentException invalid) {
            throw new UsernameNotFoundException("account not found");
        }
        User user = users.findByEmail(email).orElseThrow(() -> new UsernameNotFoundException("account not found"));
        PasswordCredential credential = credentials.findByUserId(user.id())
                .orElseThrow(() -> new UsernameNotFoundException("account not found"));
        return new AccountUserDetails(user.id(), email.value(), credential.passwordHash(), user.isActive());
    }
}

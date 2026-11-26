package br.com.eifala.identity.infrastructure.security;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Short-lived view of an account used only while Spring Security verifies a login. It never leaves the
 * authentication process: the session stores a {@link SessionUser} instead. The hash is erased after
 * authentication.
 */
final class AccountUserDetails implements UserDetails, CredentialsContainer {

    private final UUID userId;
    private final String email;
    private final boolean active;
    private String passwordHash;

    AccountUserDetails(UUID userId, String email, String passwordHash, boolean active) {
        this.userId = userId;
        this.email = email;
        this.passwordHash = passwordHash;
        this.active = active;
    }

    UUID userId() {
        return userId;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }

    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }

    @Override
    public String toString() {
        return "AccountUserDetails[userId=" + userId + "]";
    }
}

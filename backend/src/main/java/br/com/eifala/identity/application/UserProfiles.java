package br.com.eifala.identity.application;

import br.com.eifala.identity.application.port.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Read access to the profile of an authenticated user, by the id taken from the session. */
@Service
public class UserProfiles {

    private final UserRepository users;

    public UserProfiles(UserRepository users) {
        this.users = users;
    }

    /** The profile of an active user; empty when the user no longer exists or is inactive. */
    public Optional<UserProfile> activeProfile(UUID userId) {
        return users.findById(userId)
                .filter(user -> user.isActive())
                .map(user -> new UserProfile(user.id(), user.displayName(), user.email().value()));
    }
}

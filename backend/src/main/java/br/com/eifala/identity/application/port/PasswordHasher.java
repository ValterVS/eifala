package br.com.eifala.identity.application.port;

/** Produces the encoded hash stored in a {@link br.com.eifala.identity.domain.PasswordCredential}. */
public interface PasswordHasher {

    /** Hashes a password already accepted by {@link br.com.eifala.identity.domain.PasswordPolicy}. */
    String hash(String password);
}

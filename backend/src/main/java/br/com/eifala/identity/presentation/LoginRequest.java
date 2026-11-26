package br.com.eifala.identity.presentation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/**
 * Login input. Only presence and gross size are validated here, to bound the work done per request;
 * format problems are reported as the same generic authentication failure as wrong credentials.
 */
record LoginRequest(
        @NotBlank @Size(max = 320) String email,
        @NotEmpty @Size(max = 1024) String password) {

    /** Never prints the password. */
    @Override
    public String toString() {
        return "LoginRequest[redacted]";
    }
}

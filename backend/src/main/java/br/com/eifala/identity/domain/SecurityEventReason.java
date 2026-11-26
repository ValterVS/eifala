package br.com.eifala.identity.domain;

/**
 * Why a security event failed or was denied. Recorded for investigation only: the API never reveals
 * these reasons to clients (a failed login is always reported generically).
 */
public enum SecurityEventReason {
    /** Existing, active account; wrong password. */
    BAD_CREDENTIALS,
    /** No account with the submitted e-mail. No user id is recorded. */
    UNKNOWN_ACCOUNT,
    /** The account exists but is inactive. */
    USER_INACTIVE,
    /** Too many recent failures for the account; the attempt was not evaluated. */
    RATE_LIMITED,
    /** The user has no membership in the requested workspace (or the workspace does not exist). */
    NO_MEMBERSHIP,
    MEMBERSHIP_INACTIVE,
    WORKSPACE_INACTIVE,
    /** The session reached its maximum absolute duration. */
    ABSOLUTE_TIMEOUT,
    /** The session refers to a user that can no longer be found. */
    USER_NOT_FOUND
}

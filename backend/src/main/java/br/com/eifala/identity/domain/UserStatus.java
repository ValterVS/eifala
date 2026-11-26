package br.com.eifala.identity.domain;

/** Whether a user may authenticate at all. Inactive users cannot log in and lose existing sessions. */
public enum UserStatus {
    ACTIVE,
    INACTIVE
}

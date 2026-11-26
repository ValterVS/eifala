package br.com.eifala.identity.domain;

/** Security events recorded in the audit trail. Only events actually produced by the system exist here. */
public enum SecurityEventType {
    LOGIN_SUCCEEDED,
    LOGIN_FAILED,
    LOGOUT,
    WORKSPACE_SELECTED,
    WORKSPACE_ACCESS_DENIED,
    SESSION_INVALIDATED
}

-- Ei, fala! initial security audit trail (docs/security.md, "Auditoria").
-- Minimal by design: no e-mail addresses, IP addresses, cookies, CSRF tokens, session identifiers,
-- passwords or hashes are stored. Rows are append-only; deletion is reserved for the retention job.

CREATE FUNCTION reject_audit_event_update() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'security audit events are immutable'
        USING ERRCODE = 'integrity_constraint_violation';
END;
$$;

CREATE TABLE security_audit_events
(
    id           UUID        NOT NULL,
    event_type   VARCHAR(32) NOT NULL,
    -- Known user only; never filled for attempts against unknown accounts.
    user_id      UUID,
    -- Workspace involved or requested. No foreign key on purpose: a denied request may name an id that
    -- does not exist, and recording it must not fail.
    workspace_id UUID,
    reason       VARCHAR(32),
    occurred_at  TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_security_audit_events PRIMARY KEY (id),
    CONSTRAINT fk_security_audit_events_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_security_audit_events_type CHECK (event_type IN (
        'LOGIN_SUCCEEDED', 'LOGIN_FAILED', 'LOGOUT', 'WORKSPACE_SELECTED', 'WORKSPACE_ACCESS_DENIED',
        'SESSION_INVALIDATED')),
    CONSTRAINT ck_security_audit_events_reason CHECK (reason IS NULL OR reason IN (
        'BAD_CREDENTIALS', 'UNKNOWN_ACCOUNT', 'USER_INACTIVE', 'RATE_LIMITED', 'NO_MEMBERSHIP',
        'MEMBERSHIP_INACTIVE', 'WORKSPACE_INACTIVE', 'ABSOLUTE_TIMEOUT', 'USER_NOT_FOUND')),
    -- Who: every event but a failed login refers to a known user.
    CONSTRAINT ck_security_audit_events_user_presence
        CHECK (event_type = 'LOGIN_FAILED' OR user_id IS NOT NULL),
    -- Why: failures and denials always carry a reason; successes never do.
    CONSTRAINT ck_security_audit_events_reason_presence CHECK (
        (event_type IN ('LOGIN_FAILED', 'WORKSPACE_ACCESS_DENIED', 'SESSION_INVALIDATED')) = (reason IS NOT NULL)),
    CONSTRAINT ck_security_audit_events_workspace_presence CHECK (
        event_type NOT IN ('WORKSPACE_SELECTED', 'WORKSPACE_ACCESS_DENIED') OR workspace_id IS NOT NULL)
);

-- Retention purge (SecurityAuditRetention) and time-ordered investigation.
CREATE INDEX ix_security_audit_events_occurred ON security_audit_events (occurred_at);
-- Investigation of one user's security history.
CREATE INDEX ix_security_audit_events_user_occurred ON security_audit_events (user_id, occurred_at);

CREATE TRIGGER tr_security_audit_events_immutable
    BEFORE UPDATE ON security_audit_events
    FOR EACH ROW EXECUTE FUNCTION reject_audit_event_update();

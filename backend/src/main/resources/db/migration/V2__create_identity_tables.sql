-- Ei, fala! identity: global users, their password credentials and their memberships in workspaces.
-- Mirrors the Java domain (identity.domain.User, workspace.domain.WorkspaceMembership).
-- See docs/authentication.md and docs/persistence.md for rationale.
--
-- Conventions are the same as V1: application-generated UUIDs, TIMESTAMPTZ, enums as VARCHAR + CHECK,
-- non-blank checks over ASCII whitespace only, no ON DELETE CASCADE.

-- ---------------------------------------------------------------------------------------------
-- users: global identity, not owned by any workspace
-- ---------------------------------------------------------------------------------------------

CREATE TABLE users
(
    id           UUID         NOT NULL,
    -- Normalized by the domain (EmailAddress): printable ASCII, lower case. Globally unique login identifier.
    email        VARCHAR(254) NOT NULL,
    display_name TEXT         NOT NULL,
    status       VARCHAR(16)  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_email_format
        CHECK (email ~ '^[!-?A-~]+@[!-?A-~]+$' AND email = lower(email)),
    CONSTRAINT ck_users_display_name_not_blank CHECK (display_name ~ '[^ \t\n\r\f\v]'),
    -- Same limit as User.MAX_DISPLAY_NAME_LENGTH; both count Unicode code points.
    CONSTRAINT ck_users_display_name_length CHECK (char_length(display_name) <= 100),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    CONSTRAINT ck_users_updated_after_created CHECK (updated_at >= created_at)
);

-- ---------------------------------------------------------------------------------------------
-- user_credentials: kept apart from users so that the public representation never carries secrets
-- ---------------------------------------------------------------------------------------------

CREATE TABLE user_credentials
(
    user_id       UUID        NOT NULL,
    -- Self-describing encoded hash ({id}$argon2id$v=19$m=...,t=...,p=...$salt$hash). Never a plain password.
    password_hash TEXT        NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_user_credentials PRIMARY KEY (user_id),
    CONSTRAINT fk_user_credentials_user FOREIGN KEY (user_id) REFERENCES users (id),
    -- Every stored hash names its algorithm, so the encoder can evolve without ambiguity.
    CONSTRAINT ck_user_credentials_hash_format CHECK (password_hash ~ '^\{[a-z0-9@._-]+\}.+$'),
    CONSTRAINT ck_user_credentials_hash_length CHECK (char_length(password_hash) <= 512),
    CONSTRAINT ck_user_credentials_updated_after_created CHECK (updated_at >= created_at)
);

-- ---------------------------------------------------------------------------------------------
-- workspace_memberships: link between a user and a workspace, with the role in that workspace
-- ---------------------------------------------------------------------------------------------

-- The (workspace_id, user_id) pair identifies a membership and is referenced by conversations and
-- messages, so it can never be rewritten.
CREATE FUNCTION reject_membership_identity_change() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    IF NEW.workspace_id IS DISTINCT FROM OLD.workspace_id OR NEW.user_id IS DISTINCT FROM OLD.user_id THEN
        RAISE EXCEPTION 'workspace_id and user_id of workspace_memberships are immutable'
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TABLE workspace_memberships
(
    workspace_id UUID        NOT NULL,
    user_id      UUID        NOT NULL,
    role         VARCHAR(16) NOT NULL,
    status       VARCHAR(16) NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL,
    updated_at   TIMESTAMPTZ NOT NULL,
    -- One membership per user and workspace; also the target of the agent foreign keys (V3).
    CONSTRAINT pk_workspace_memberships PRIMARY KEY (workspace_id, user_id),
    CONSTRAINT fk_workspace_memberships_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces (id),
    CONSTRAINT fk_workspace_memberships_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_workspace_memberships_role CHECK (role IN ('OWNER', 'ADMIN', 'AGENT')),
    CONSTRAINT ck_workspace_memberships_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    CONSTRAINT ck_workspace_memberships_updated_after_created CHECK (updated_at >= created_at)
);

-- Workspaces accessible to a user (WorkspaceMembershipRepository.findAccessibleByUserId).
CREATE INDEX ix_workspace_memberships_user ON workspace_memberships (user_id, workspace_id);

CREATE TRIGGER tr_workspace_memberships_identity_immutable
    BEFORE UPDATE ON workspace_memberships
    FOR EACH ROW EXECUTE FUNCTION reject_membership_identity_change();

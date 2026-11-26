-- Ei, fala! agent integrity: agents referenced by conversations and messages must be members of the
-- same workspace. The foreign keys guarantee relational membership only; whether a membership is still
-- ACTIVE, and whether the agent may act now, is checked by the application operations that create new
-- assignments or messages. Historical rows stay valid after a membership is deactivated, because
-- memberships are never deleted and the foreign keys do not look at their status.

-- ---------------------------------------------------------------------------------------------
-- Existing data check: fail explicitly instead of deleting or rewriting anything.
-- ---------------------------------------------------------------------------------------------

DO
$$
DECLARE
    orphan_assignments BIGINT;
    orphan_messages    BIGINT;
BEGIN
    SELECT count(*)
    INTO orphan_assignments
    FROM conversations c
    WHERE c.assigned_agent_id IS NOT NULL
      AND NOT EXISTS (SELECT 1
                      FROM workspace_memberships m
                      WHERE m.workspace_id = c.workspace_id
                        AND m.user_id = c.assigned_agent_id);

    SELECT count(*)
    INTO orphan_messages
    FROM messages msg
    WHERE msg.author_type = 'HUMAN_AGENT'
      AND NOT EXISTS (SELECT 1
                      FROM workspace_memberships m
                      WHERE m.workspace_id = msg.workspace_id
                        AND m.user_id = msg.author_id);

    IF orphan_assignments > 0 OR orphan_messages > 0 THEN
        RAISE EXCEPTION 'Cannot enforce agent membership: % conversation(s) and % message(s) reference agents without a membership in their workspace. Create the missing users and memberships (or review the data) before migrating; nothing was changed.',
            orphan_assignments, orphan_messages
            USING ERRCODE = 'foreign_key_violation';
    END IF;
END;
$$;

-- ---------------------------------------------------------------------------------------------
-- conversations.assigned_agent_id -> workspace_memberships
-- ---------------------------------------------------------------------------------------------

-- NULL is still allowed where the domain allows it (MATCH SIMPLE skips rows with a NULL column).
ALTER TABLE conversations
    ADD CONSTRAINT fk_conversations_assigned_agent
        FOREIGN KEY (workspace_id, assigned_agent_id) REFERENCES workspace_memberships (workspace_id, user_id);

COMMENT ON COLUMN conversations.assigned_agent_id IS
    'User handling (or who last handled) the conversation; must be a member of the same workspace.';

-- ---------------------------------------------------------------------------------------------
-- messages.author_id for HUMAN_AGENT -> workspace_memberships
-- ---------------------------------------------------------------------------------------------

-- Derived: the author id only when the author is a human agent. Mirrors contact_author_id (V1), so the
-- database verifies the author without a polymorphic foreign key. Adding a stored generated column does
-- not fire the row triggers, so message immutability (tr_messages_immutable) is preserved.
ALTER TABLE messages
    ADD COLUMN human_agent_author_id UUID
        GENERATED ALWAYS AS (CASE WHEN author_type = 'HUMAN_AGENT' THEN author_id END) STORED;

ALTER TABLE messages
    ADD CONSTRAINT fk_messages_human_agent_author
        FOREIGN KEY (workspace_id, human_agent_author_id) REFERENCES workspace_memberships (workspace_id, user_id);

package br.com.eifala.identity.domain;

import static br.com.eifala.shared.domain.DomainChecks.requireId;
import static br.com.eifala.shared.domain.DomainChecks.requireNonNull;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * One entry of the security audit trail. Deliberately minimal: it never holds e-mail addresses,
 * passwords, hashes, cookies, CSRF tokens, session identifiers or request bodies.
 *
 * <p>Rules (mirrored by CHECK constraints): every event except {@code LOGIN_FAILED} names a known user;
 * failures and denials carry a reason and successes never do; workspace events name the workspace.
 */
public record SecurityEvent(UUID id, SecurityEventType type, UUID userId, UUID workspaceId,
        SecurityEventReason reason, Instant occurredAt) {

    private static final Set<SecurityEventType> WITH_REASON = EnumSet.of(SecurityEventType.LOGIN_FAILED,
            SecurityEventType.WORKSPACE_ACCESS_DENIED, SecurityEventType.SESSION_INVALIDATED);
    private static final Set<SecurityEventType> WITH_WORKSPACE = EnumSet.of(SecurityEventType.WORKSPACE_SELECTED,
            SecurityEventType.WORKSPACE_ACCESS_DENIED);

    public SecurityEvent {
        requireId(id, "id");
        requireNonNull(type, "type");
        requireNonNull(occurredAt, "occurredAt");
        if (userId != null) {
            requireId(userId, "userId");
        } else if (type != SecurityEventType.LOGIN_FAILED) {
            throw new IllegalArgumentException("userId is required for " + type);
        }
        if (WITH_REASON.contains(type) != (reason != null)) {
            throw new IllegalArgumentException("reason must be present exactly for failures and denials");
        }
        if (WITH_WORKSPACE.contains(type) && workspaceId == null) {
            throw new IllegalArgumentException("workspaceId is required for " + type);
        }
    }

    public Optional<UUID> user() {
        return Optional.ofNullable(userId);
    }
}

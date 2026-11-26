package br.com.eifala.identity.application.port;

import br.com.eifala.identity.domain.SecurityEvent;
import java.time.Instant;

/** Append-only store of security events. */
public interface SecurityAuditLog {

    /**
     * Stores the event in a transaction of its own, so it is kept even when the caller's operation
     * fails or is rolled back.
     */
    void append(SecurityEvent event);

    /** Deletes events that occurred before the given instant (retention policy). Returns how many. */
    int deleteOccurredBefore(Instant threshold);
}

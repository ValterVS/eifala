package br.com.eifala.shared.infrastructure.persistence;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * PostgreSQL {@code TIMESTAMPTZ} stores microseconds while {@link Instant} may carry nanoseconds.
 * Mappers truncate explicitly (instead of letting the database round) so that stored values are
 * predictable and ordering relations such as {@code updatedAt >= createdAt} are preserved.
 */
public final class PersistenceInstants {

    private PersistenceInstants() {
    }

    public static Instant toStoredPrecision(Instant instant) {
        return instant == null ? null : instant.truncatedTo(ChronoUnit.MICROS);
    }
}

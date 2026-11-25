package br.com.eifala.shared.application;

import java.util.UUID;

/**
 * Raised when an update targets an aggregate that does not exist in the given scope (for
 * tenant-owned aggregates: the given workspace). An aggregate stored under another workspace is
 * reported exactly like a missing one, so callers cannot probe other workspaces.
 */
public class AggregateNotFoundException extends RuntimeException {

    public AggregateNotFoundException(String aggregate, UUID id) {
        super(aggregate + " " + id + " not found");
    }
}

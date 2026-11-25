package br.com.eifala.shared.application;

/**
 * Bounded page request used by repository listing contracts. Listings are never unbounded.
 *
 * @param page zero-based page index
 * @param size number of items per page, between 1 and {@link #MAX_SIZE}
 */
public record PageQuery(int page, int size) {

    public static final int MAX_SIZE = 200;

    public PageQuery {
        if (page < 0) {
            throw new IllegalArgumentException("page must not be negative");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new IllegalArgumentException("size must be between 1 and " + MAX_SIZE);
        }
    }

    public static PageQuery first(int size) {
        return new PageQuery(0, size);
    }
}

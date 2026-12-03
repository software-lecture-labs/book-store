package com.bookstore.customer.domain;

import com.bookstore.shared.kernel.error.RuleViolationException;

/**
 * The rule for the size of a customer's favorite list (ACC-10). The limit keeps the list a short
 * list: the pages load every favorite id at once to mark the books on a catalog page, and a client
 * that skips the pages cannot grow the table without bound.
 */
public final class FavoritePolicy {

    /** The most books a customer may keep as favorites. */
    public static final int MAX_FAVORITES = 100;

    /** Error code when the list is full. */
    public static final String LIMIT_REACHED = "favorite.limit-reached";

    private FavoritePolicy() {
    }

    /**
     * Checks that one more book fits.
     *
     * @param current how many favorites the customer already has
     * @throws RuleViolationException if the list is full
     */
    public static void checkRoomForOneMore(int current) {
        if (current >= MAX_FAVORITES) {
            throw new RuleViolationException(LIMIT_REACHED,
                    "A customer may keep at most " + MAX_FAVORITES + " favorite books");
        }
    }
}

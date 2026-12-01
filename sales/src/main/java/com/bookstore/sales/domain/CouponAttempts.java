package com.bookstore.sales.domain;

import com.bookstore.shared.kernel.identity.CustomerId;

import java.time.Instant;

/**
 * Remembers when each customer tried a coupon code, so that nobody can guess codes by trying many
 * of them (ORD-13). The records are kept in the database, so the limit holds across servers and
 * restarts.
 */
public interface CouponAttempts {

    /**
     * Records that a customer tried a code.
     *
     * @param customerId the customer
     * @param at         when
     */
    void record(CustomerId customerId, Instant at);

    /**
     * Counts a customer's attempts since a moment, the one being made included.
     *
     * @param customerId the customer
     * @param since      the start of the window
     * @return the number of attempts at or after {@code since}
     */
    int countSince(CustomerId customerId, Instant since);

    /**
     * Forgets the attempts made before a moment; they no longer count against anybody.
     *
     * @param before the end of what is forgotten
     */
    void forgetBefore(Instant before);
}

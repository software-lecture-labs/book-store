package com.bookstore.customer.domain;

import com.bookstore.shared.kernel.identity.CustomerId;

import java.time.Instant;

import java.util.Optional;

/** Where password resets are kept until they are used or expire (ACC-9). */
public interface PasswordResetRepository {

    /**
     * Stores a new reset.
     *
     * @param reset the reset
     */
    void add(PasswordReset reset);

    /**
     * Finds a reset by the hash of its token.
     *
     * @param tokenHash the hash, see {@link PasswordReset#hashOf(String)}
     * @return the reset, if one was issued with that token
     */
    Optional<PasswordReset> findByTokenHash(String tokenHash);

    /**
     * Removes one reset, to use it. Of several transactions removing the same reset, only one
     * removes it; the others wait for it and find nothing.
     *
     * @param tokenHash the hash of its token
     * @return {@code true} if this call removed it, {@code false} if it was not (or no longer) stored
     */
    boolean remove(String tokenHash);

    /**
     * Counts a customer's resets.
     *
     * @param customerId the customer
     * @return how many are stored
     */
    int countFor(CustomerId customerId);

    /**
     * Removes the resets that have expired, of every customer.
     *
     * @param now the current time
     */
    void removeExpired(Instant now);

    /**
     * Removes every reset of a customer, once one of them was used.
     *
     * @param customerId the customer
     */
    void removeAllFor(CustomerId customerId);
}

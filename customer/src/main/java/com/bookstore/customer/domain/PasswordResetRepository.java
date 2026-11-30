package com.bookstore.customer.domain;

import com.bookstore.shared.kernel.identity.CustomerId;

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
     * Removes every reset of a customer, once one of them was used.
     *
     * @param customerId the customer
     */
    void removeAllFor(CustomerId customerId);
}

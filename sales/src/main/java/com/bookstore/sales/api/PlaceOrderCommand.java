package com.bookstore.sales.api;

import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.validation.Guard;

/**
 * The checkout form (ORD-2).
 *
 * @param customerId     the signed-in customer
 * @param addressId      the chosen saved address
 * @param paymentMethod  the chosen payment method: {@code CREDIT_CARD}, {@code BANK_TRANSFER} or
 *                       {@code CASH_ON_DELIVERY}
 * @param idempotencyKey the client's key for this order, so a repeat does not place a second one
 *                       (ADR-0022); {@code null} without a key
 * @param couponCode     the discount coupon the customer typed, or {@code null} (ORD-13)
 */
public record PlaceOrderCommand(CustomerId customerId, long addressId, String paymentMethod, String idempotencyKey,
                                String couponCode) {

    /** Rejects a missing payment method. */
    public PlaceOrderCommand {
        Guard.requireNonNull(paymentMethod, "paymentMethod");
    }

    /**
     * A form without a coupon.
     *
     * @param customerId     the signed-in customer
     * @param addressId      the chosen saved address
     * @param paymentMethod  the chosen payment method
     * @param idempotencyKey the client's key for this order, or {@code null}
     */
    public PlaceOrderCommand(CustomerId customerId, long addressId, String paymentMethod, String idempotencyKey) {
        this(customerId, addressId, paymentMethod, idempotencyKey, null);
    }

    /**
     * A form without an idempotency key or a coupon.
     *
     * @param customerId    the signed-in customer
     * @param addressId     the chosen saved address
     * @param paymentMethod the chosen payment method
     */
    public PlaceOrderCommand(CustomerId customerId, long addressId, String paymentMethod) {
        this(customerId, addressId, paymentMethod, null, null);
    }
}

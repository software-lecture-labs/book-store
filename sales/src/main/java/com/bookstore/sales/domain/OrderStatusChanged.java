package com.bookstore.sales.domain;

import com.bookstore.shared.kernel.identity.CustomerId;

import java.time.Instant;
import java.util.Objects;

/**
 * An order has moved from one status to another.
 *
 * @param orderNumber the order's number
 * @param customerId  the order's owner
 * @param from        the previous status
 * @param to          the new status
 * @param occurredAt  when the change happened
 * @param shipment    the courier and tracking number when the order shipped with them, else {@code null};
 *                    the customer's notification carries them, so they can follow the parcel (ORD-9, ORD-12)
 */
public record OrderStatusChanged(
        OrderNumber orderNumber, CustomerId customerId, OrderStatus from, OrderStatus to, Instant occurredAt,
        Shipment shipment)
        implements OrderEvent {

    /**
     * Creates the event of a change without a shipment.
     *
     * @param orderNumber the order's number
     * @param customerId  the order's owner
     * @param from        the previous status
     * @param to          the new status
     * @param occurredAt  when the change happened
     */
    public OrderStatusChanged(OrderNumber orderNumber, CustomerId customerId, OrderStatus from, OrderStatus to,
                              Instant occurredAt) {
        this(orderNumber, customerId, from, to, occurredAt, null);
    }

    /** Rejects missing parts. */
    public OrderStatusChanged {
        Objects.requireNonNull(orderNumber, "orderNumber");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}

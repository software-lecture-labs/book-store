package com.bookstore.sales.domain;

import com.bookstore.shared.kernel.validation.Guard;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;

/**
 * The administrator's order-list filters (ADM-11) with the chosen days turned into moments. A day
 * is a store day in Istanbul ({@link StoreDays}), whatever time zone the server runs in, so an
 * order placed at 00:30 in Istanbul shows up under that day.
 *
 * @param status         the status, or {@code null} for every status
 * @param fromInclusive  the first instant, or {@code null}
 * @param untilExclusive the exclusive upper instant, or {@code null}
 * @param orderNumber    a case-insensitive fragment, or {@code null}
 */
public record OrderSearchCriteria(OrderStatus status, Instant fromInclusive, Instant untilExclusive,
                                  String orderNumber) {

    private static final LocalDate EARLIEST = LocalDate.of(1, 1, 1);
    private static final LocalDate LATEST = LocalDate.of(9999, 12, 31);

    /** Rejects an inverted range and normalizes the optional order-number fragment. */
    public OrderSearchCriteria {
        if (fromInclusive != null && untilExclusive != null) {
            Guard.require(fromInclusive.isBefore(untilExclusive), "from", "must be before the exclusive end");
        }
        orderNumber = Guard.optionalText(orderNumber, "orderNumber", 14).toUpperCase(Locale.ROOT);
        if (orderNumber.isEmpty()) {
            orderNumber = null;
        }
    }

    /**
     * Builds the filters from store days, both ends included. The rules hold for every caller,
     * not only for the admin page.
     *
     * @param status      the status, or {@code null}
     * @param from        the first day, or {@code null}
     * @param to          the last day, or {@code null}
     * @param orderNumber a fragment of the order number, or {@code null}
     * @return the filters
     * @throws com.bookstore.shared.kernel.error.ValidationException if a year is outside 1 to 9999
     *         or {@code to} comes before {@code from}
     */
    public static OrderSearchCriteria forStoreDays(OrderStatus status, LocalDate from, LocalDate to,
                                                   String orderNumber) {
        Guard.require(from == null || supported(from), "from", "year must be between 1 and 9999");
        Guard.require(to == null || supported(to), "to", "year must be between 1 and 9999");
        if (from != null && to != null) {
            Guard.require(!to.isBefore(from), "to", "must not be before from");
        }
        return new OrderSearchCriteria(status, from == null ? null : StoreDays.startOf(from),
                to == null ? null : StoreDays.startOf(to.plusDays(1)), orderNumber);
    }

    private static boolean supported(LocalDate date) {
        return !date.isBefore(EARLIEST) && !date.isAfter(LATEST);
    }
}

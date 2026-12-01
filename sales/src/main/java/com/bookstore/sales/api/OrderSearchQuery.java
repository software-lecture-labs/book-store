package com.bookstore.sales.api;

import com.bookstore.shared.kernel.validation.Guard;

import java.time.LocalDate;

/**
 * Filters for the administrator's order list (ADM-11). Days are store days in Istanbul; the use
 * case checks them ({@code OrderSearchCriteria.forStoreDays}).
 *
 * @param status      the status, or {@code null} for every status
 * @param orderNumber a case-insensitive fragment of the order number, or {@code null}
 * @param from        the first order day, inclusive, or {@code null}
 * @param to          the last order day, inclusive, or {@code null}
 */
public record OrderSearchQuery(String status, String orderNumber, LocalDate from, LocalDate to) {

    /** Trims the optional texts; a blank one means no filter. */
    public OrderSearchQuery {
        status = orNull(Guard.optionalText(status, "status", 20));
        orderNumber = orNull(Guard.optionalText(orderNumber, "orderNumber", 14));
    }

    private static String orNull(String text) {
        return text.isEmpty() ? null : text;
    }
}

package com.bookstore.sales.api;

import com.bookstore.shared.kernel.error.ConflictException;
import com.bookstore.shared.kernel.error.NotFoundException;
import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.error.ValidationException;
import com.bookstore.shared.kernel.paging.Page;
import com.bookstore.shared.kernel.paging.PageRequest;

import java.time.LocalDate;

/**
 * Order management for administrators (ORD-6, ORD-7, ADM-5) and the sales report (ADM-12).
 */
public interface OrderAdminFacade {

    /**
     * Returns one page of all orders, newest first.
     *
     * @param page which page to return
     * @return the page
     */
    Page<OrderSummary> orders(PageRequest page);

    /**
     * Returns one page of the orders in one status, newest first.
     *
     * @param status the status, for example {@code "SHIPPED"}
     * @param page   which page to return
     * @return the page
     * @throws ValidationException if the status is unknown
     */
    Page<OrderSummary> ordersIn(String status, PageRequest page);

    /**
     * Returns any order.
     *
     * @param orderNumber the order number
     * @return the order
     * @throws NotFoundException if there is no such order
     */
    OrderDetails order(String orderNumber);

    /**
     * Moves an order to another status. Cancelling puts the copies back into stock (ORD-7).
     *
     * @param orderNumber the order number
     * @param target      the new status, for example {@code "SHIPPED"}
     * @return the updated order
     * @throws ValidationException if the status is unknown
     * @throws ConflictException   if the change is not allowed from the current status (ORD-6)
     */
    OrderDetails changeStatus(String orderNumber, String target);

    /**
     * Returns the paid, shipped and delivered sales of a period of store days (ADM-12). Days are
     * days in Istanbul whatever the server's time zone; cancelled orders never count.
     *
     * @param from the first day, or {@code null} for 30 days up to {@code to}
     * @param to   the last day, or {@code null} for today in Istanbul
     * @return totals per day and the book rankings
     * @throws RuleViolationException if the period ends before it starts or spans more than 366 days
     * @throws ValidationException    if a year is outside 1 to 9999
     */
    SalesReport salesReport(LocalDate from, LocalDate to);
}

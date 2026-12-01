package com.bookstore.sales.rest;

import com.bookstore.sales.api.OrderAdminFacade;
import com.bookstore.sales.api.SalesReport;
import com.bookstore.shared.web.Callers;
import com.bookstore.shared.web.Params;
import com.bookstore.shared.web.WebException;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

/**
 * The sales report for administrators (ADM-12): {@code GET /api/v1/admin/sales?from=&to=} with
 * store days in {@code YYYY-MM-DD}. Only a signed-in {@code ADMIN} reads it: anonymous callers get
 * 401, customers 403. A malformed date is a 400 {@code request.bad-parameter}; the period's rules
 * (order of the days, at most 366 days) are the domain's and answer 422.
 */
@Path("admin/sales")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
public class AdminSalesResource {

    private final OrderAdminFacade orders;

    /**
     * Creates the resource.
     *
     * @param orders the order management use cases
     */
    @Inject
    public AdminSalesResource(OrderAdminFacade orders) {
        this.orders = orders;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected AdminSalesResource() {
        this(null);
    }

    /**
     * Returns the paid, shipped and delivered sales of a period.
     *
     * @param security the request's security
     * @param from     the first day, inclusive; 30 days up to {@code to} when missing
     * @param to       the last day, inclusive; today in Istanbul when missing
     * @return the report
     */
    @GET
    public SalesReport report(@Context SecurityContext security, @QueryParam("from") String from,
                              @QueryParam("to") String to) {
        Callers.administrator(security);
        return orders.salesReport(date("from", from), date("to", to));
    }

    private static LocalDate date(String name, String value) {
        String text = Params.optional(value);
        if (text == null) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw WebException.badRequest("request.bad-parameter", name + " must use YYYY-MM-DD format");
        }
    }
}

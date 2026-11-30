package com.bookstore.sales.rest;

import com.bookstore.sales.api.CouponFacade;
import com.bookstore.sales.api.CouponView;
import com.bookstore.sales.rest.SalesRequests.CouponActiveRequest;
import com.bookstore.sales.rest.SalesRequests.CouponRequest;
import com.bookstore.shared.web.Callers;
import com.bookstore.shared.web.WebException;

import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

/**
 * The administrator's discount coupons (ORD-13).
 *
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><td>{@code GET /api/v1/admin/coupons}</td><td>every coupon, the latest last day first</td></tr>
 *   <tr><td>{@code POST /api/v1/admin/coupons}</td><td>create a coupon; 409 if the code is used</td></tr>
 *   <tr><td>{@code PUT /api/v1/admin/coupons/{code}/active}</td><td>switch a coupon on or off</td></tr>
 * </table>
 */
@Path("admin/coupons")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
public class AdminCouponResource {

    private final CouponFacade coupons;

    /**
     * Creates the resource.
     *
     * @param coupons the coupon use cases
     */
    @Inject
    public AdminCouponResource(CouponFacade coupons) {
        this.coupons = coupons;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected AdminCouponResource() {
        this(null);
    }

    /** @param security the request's security @return every coupon */
    @GET
    public List<CouponView> list(@Context SecurityContext security) {
        Callers.administrator(security);
        return coupons.coupons();
    }

    /** @param security the request's security @param coupon the new coupon @return 201 with the coupon */
    @POST
    public Response create(@Context SecurityContext security, @Valid @NotNull CouponRequest coupon) {
        Callers.administrator(security);
        CouponView created = coupons.create(coupon.code(), coupon.percent(), dateOf(coupon.lastDay()));
        return Response.created(URI.create("admin/coupons/" + created.code())).entity(created).build();
    }

    /** @param security the request's security @param code the coupon @param change on or off @return the coupon */
    @PUT
    @Path("{code}/active")
    public CouponView setActive(@Context SecurityContext security, @PathParam("code") String code,
                                @Valid @NotNull CouponActiveRequest change) {
        Callers.administrator(security);
        return coupons.setActive(code, change.active());
    }

    private static LocalDate dateOf(String text) {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw WebException.badRequest("request.bad-parameter", "lastDay must be a real date as YYYY-MM-DD");
        }
    }
}

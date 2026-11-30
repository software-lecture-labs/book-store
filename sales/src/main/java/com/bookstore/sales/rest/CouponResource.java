package com.bookstore.sales.rest;

import com.bookstore.sales.api.CouponFacade;
import com.bookstore.sales.api.CouponView;
import com.bookstore.shared.web.Callers;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

/**
 * {@code GET /api/v1/coupons/{code}}: a signed-in customer checks a discount code at checkout before
 * placing the order (ORD-13). The order checks it again.
 */
@Path("coupons")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
public class CouponResource {

    private final CouponFacade coupons;

    /**
     * Creates the resource.
     *
     * @param coupons the coupon use cases
     */
    @Inject
    public CouponResource(CouponFacade coupons) {
        this.coupons = coupons;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected CouponResource() {
        this(null);
    }

    /**
     * Checks a code.
     *
     * @param security the request's security
     * @param code     the code as typed
     * @return the coupon, or a 422 problem {@code coupon.invalid}
     */
    @GET
    @Path("{code}")
    public CouponView check(@Context SecurityContext security, @PathParam("code") String code) {
        Callers.customer(security);
        return coupons.check(code);
    }
}

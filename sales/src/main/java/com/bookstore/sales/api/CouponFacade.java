package com.bookstore.sales.api;

import com.bookstore.shared.kernel.error.ConflictException;
import com.bookstore.shared.kernel.error.NotFoundException;
import com.bookstore.shared.kernel.error.ValidationException;

import java.time.LocalDate;
import java.util.List;

/**
 * The administrator's discount coupons (ORD-13, ADM-10): hand codes out and switch them off. Customers
 * use a code through {@link CheckoutFacade#quote} and {@link CheckoutFacade#placeOrder}.
 */
public interface CouponFacade {

    /**
     * Lists every coupon for the administrator, the latest last day first.
     *
     * @return the coupons
     */
    List<CouponView> coupons();

    /**
     * Creates a coupon.
     *
     * @param code    6 to 20 letters, digits or hyphens
     * @param percent the discount, from 1 to 90
     * @param lastDay the last day it can be used, not in the past
     * @return the coupon
     * @throws ValidationException if a value is invalid
     * @throws ConflictException   {@code coupon.code-taken} if the code is already used
     */
    CouponView create(String code, int percent, LocalDate lastDay);

    /**
     * Switches a coupon on or off. Orders that used it keep their discount.
     *
     * @param code   the code
     * @param active whether customers may use it
     * @return the coupon
     * @throws NotFoundException if there is no such coupon
     */
    CouponView setActive(String code, boolean active);
}

package com.bookstore.sales.api;

import com.bookstore.shared.kernel.error.ConflictException;
import com.bookstore.shared.kernel.error.NotFoundException;
import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.error.ValidationException;

import java.time.LocalDate;
import java.util.List;

/**
 * Discount coupons (ORD-13): customers check a code at checkout, administrators hand codes out and
 * switch them off.
 */
public interface CouponFacade {

    /**
     * Checks a code a customer typed at checkout.
     *
     * @param code the code as typed; case does not matter
     * @return the coupon
     * @throws RuleViolationException {@code coupon.invalid} if it does not exist, has expired or is off
     */
    CouponView check(String code);

    /**
     * Lists every coupon for the administrator, the latest last day first.
     *
     * @return the coupons
     */
    List<CouponView> coupons();

    /**
     * Creates a coupon.
     *
     * @param code    3 to 20 letters, digits or hyphens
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

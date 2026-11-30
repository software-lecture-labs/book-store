package com.bookstore.sales.domain;

import java.util.List;
import java.util.Optional;

/** Where discount coupons are kept (ORD-13). */
public interface CouponRepository {

    /**
     * Stores a new coupon or the changes to a stored one.
     *
     * @param coupon the coupon
     * @return the coupon
     * @throws com.bookstore.shared.kernel.error.ConflictException {@code coupon.code-taken} if a new
     *         coupon's code is already used
     */
    Coupon save(Coupon coupon);

    /**
     * Finds a coupon by its code.
     *
     * @param code the code, in capitals
     * @return the coupon, if there is one
     */
    Optional<Coupon> findByCode(String code);

    /**
     * Tells whether a code is used.
     *
     * @param code the code, in capitals
     * @return {@code true} if a coupon has it
     */
    boolean exists(String code);

    /**
     * Lists every coupon, the latest last day first.
     *
     * @return the coupons
     */
    List<Coupon> findAll();
}

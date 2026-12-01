package com.bookstore.sales.domain;

import java.util.List;
import java.util.Optional;

/** Where discount coupons are kept (ORD-13). */
public interface CouponRepository {

    /**
     * Stores a new coupon. The storage itself refuses a code that is already used, so two
     * administrators creating the same code at the same moment cannot both succeed, and neither
     * overwrites the other.
     *
     * @param coupon the new coupon
     * @return the coupon
     * @throws com.bookstore.shared.kernel.error.ConflictException {@code coupon.code-taken} if the code is already used
     */
    Coupon add(Coupon coupon);

    /**
     * Stores the changes to a stored coupon.
     *
     * @param coupon the coupon
     * @return the coupon
     * @throws com.bookstore.shared.kernel.error.NotFoundException if no coupon has its code
     */
    Coupon update(Coupon coupon);

    /**
     * Finds a coupon by its code.
     *
     * @param code the code, in capitals
     * @return the coupon, if there is one
     */
    Optional<Coupon> findByCode(String code);

    /**
     * Lists every coupon, the latest last day first.
     *
     * @return the coupons
     */
    List<Coupon> findAll();
}

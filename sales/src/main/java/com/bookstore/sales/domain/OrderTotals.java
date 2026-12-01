package com.bookstore.sales.domain;

import com.bookstore.shared.kernel.money.Money;
import com.bookstore.shared.kernel.validation.Guard;

/**
 * The amounts of an order: the price of the books, the coupon's discount, the shipping cost and
 * what the customer pays (ORD-11, ORD-13). This is the one place they are worked out; the order,
 * the cart and the checkout summary all take them from here, so the page never does the sums.
 *
 * @param subtotal     the price of the books
 * @param discount     the amount a coupon takes off the books; zero without one
 * @param shippingCost the shipping cost
 */
public record OrderTotals(Money subtotal, Money discount, Money shippingCost) {

    /** Validates the amounts. */
    public OrderTotals {
        Guard.requireNonNull(subtotal, "subtotal");
        Guard.requireNonNull(discount, "discount");
        Guard.requireNonNull(shippingCost, "shippingCost");
        Guard.require(!discount.isNegative() && subtotal.isAtLeast(discount), "discount",
                "must be between zero and the subtotal");
        Guard.require(!shippingCost.isNegative(), "shippingCost", "must not be negative");
    }

    /**
     * Works out the totals for books worth a subtotal. The shipping cost depends on the subtotal
     * before the discount, so a coupon never makes free shipping disappear.
     *
     * @param subtotal       the price of the books
     * @param shippingPolicy the rule for the shipping cost
     * @param coupon         the coupon to apply, or {@code null} for none; it is not checked here
     * @return the totals
     */
    public static OrderTotals of(Money subtotal, ShippingPolicy shippingPolicy, Coupon coupon) {
        Guard.requireNonNull(shippingPolicy, "shippingPolicy");
        return new OrderTotals(subtotal, coupon == null ? Money.ZERO : coupon.discountOn(subtotal),
                shippingPolicy.costFor(subtotal));
    }

    /** @return what the customer pays: subtotal minus discount plus shipping */
    public Money total() {
        return subtotal.minus(discount).plus(shippingCost);
    }
}

package com.bookstore.sales.api;

import com.bookstore.shared.kernel.money.Money;

/**
 * What the customer would pay for the cart now, with a coupon if one was given (ORD-11, ORD-13).
 * The server works it out with the same rules as the order, so the checkout page shows these
 * amounts as they are and never does the sums itself.
 *
 * @param couponCode    the coupon applied, in capitals, or {@code null}
 * @param couponPercent the coupon's discount in percent, or {@code null}
 * @param subtotal      the price of the books
 * @param discount      the amount the coupon takes off; zero without one
 * @param shippingCost  the shipping cost, worked out on the subtotal before the discount
 * @param total         what the customer would pay
 */
public record CheckoutQuote(String couponCode, Integer couponPercent, Money subtotal, Money discount,
                            Money shippingCost, Money total) {
}

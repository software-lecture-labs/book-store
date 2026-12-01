package com.bookstore.sales.api;

import com.bookstore.shared.kernel.error.ConflictException;
import com.bookstore.shared.kernel.error.NotFoundException;
import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.error.TooManyAttemptsException;
import com.bookstore.shared.kernel.identity.CustomerId;

/**
 * Turning a customer's cart into an order (ORD-1 – ORD-5), with a discount coupon (ORD-13).
 */
public interface CheckoutFacade {

    /**
     * Places an order for everything in the customer's cart.
     *
     * <p>Orders paid by card are charged at once and become {@code PAID}. Bank transfers stay
     * {@code CREATED} until an administrator records the payment (ADR-0013).
     *
     * @param command the checkout form
     * @return the new order
     * @throws CartChangedException     if the cart had to be corrected; nothing was ordered
     * @throws RuleViolationException   if the cart is empty
     * @throws ConflictException        if a book ran out of stock meanwhile
     * @throws PaymentDeclinedException if the card was refused; nothing was ordered
     * @throws NotFoundException        if the customer or the address does not exist
     */
    OrderDetails placeOrder(PlaceOrderCommand command);

    /**
     * Works out what the customer would pay for the cart now, with a discount coupon if one is
     * given (ORD-13). Every coupon code tried counts towards the guessing limit.
     *
     * @param customerId the customer
     * @param couponCode the code as typed, or {@code null} for none
     * @return the amounts
     * @throws CartChangedException     if the cart had to be corrected first
     * @throws RuleViolationException   {@code cart.empty} if the cart is empty, {@code coupon.invalid} if
     *                                  no usable coupon has the code
     * @throws TooManyAttemptsException {@code coupon.too-many-attempts} after too many codes
     */
    CheckoutQuote quote(CustomerId customerId, String couponCode);
}

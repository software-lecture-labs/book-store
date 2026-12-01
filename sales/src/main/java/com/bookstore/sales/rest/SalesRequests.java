package com.bookstore.sales.rest;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * The request bodies of the cart and order endpoints. Bean Validation checks only their format
 * (ADR-0009); whether a book is sold or in stock is the domain's business.
 */
public final class SalesRequests {

    private SalesRequests() {
    }

    /**
     * {@code POST /api/v1/cart/items}.
     *
     * @param bookId   the book
     * @param quantity how many copies to add
     */
    public record AddToCartRequest(@NotNull @Positive Long bookId, @Min(1) @Max(10) int quantity) {
    }

    /**
     * {@code PUT /api/v1/cart/items/{bookId}}.
     *
     * @param quantity the new number of copies; zero removes the book
     */
    public record QuantityRequest(@Min(0) @Max(10) int quantity) {
    }

    /**
     * {@code POST /api/v1/orders}.
     *
     * @param addressId     one of the customer's saved addresses
     * @param paymentMethod {@code CREDIT_CARD}, {@code BANK_TRANSFER} or {@code CASH_ON_DELIVERY}
     * @param couponCode    a discount coupon, optional (ORD-13)
     */
    public record PlaceOrderRequest(@NotNull @Positive Long addressId, @NotBlank String paymentMethod,
                                    @Size(max = 20) String couponCode) {
    }

    /**
     * {@code POST /api/v1/orders/quote}: the amounts for the cart with a coupon (ORD-13).
     *
     * @param couponCode the code as typed, or {@code null} for none
     */
    public record QuoteRequest(@Size(max = 20) String couponCode) {
    }

    /**
     * {@code POST /api/v1/admin/coupons} (ORD-13).
     *
     * @param code    6 to 20 letters, digits or hyphens
     * @param percent the discount, from 1 to 90
     * @param lastDay the last day it can be used, as {@code YYYY-MM-DD}
     */
    public record CouponRequest(
            @NotBlank @Size(max = 20) String code,
            @NotNull @Min(1) @Max(90) Integer percent,
            @NotBlank @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "must be a date as YYYY-MM-DD") String lastDay) {
    }

    /**
     * {@code PUT /api/v1/admin/coupons/{code}/active}.
     *
     * @param active whether customers may use the coupon
     */
    public record CouponActiveRequest(@NotNull Boolean active) {
    }

    /**
     * {@code PUT /api/v1/admin/orders/{number}/status}.
     *
     * @param status the new status, for example {@code SHIPPED}
     */
    public record StatusChangeRequest(@NotBlank String status) {
    }

    /**
     * Body of {@code PUT /api/v1/admin/orders/{number}/shipment} (ORD-12). The domain checks the
     * allowed characters.
     *
     * @param carrier        the courier's name, for example {@code "Yurtiçi Kargo"}
     * @param trackingNumber the courier's tracking number
     */
    public record ShipmentRequest(@NotBlank @Size(max = 60) String carrier,
                                  @NotBlank @Size(max = 40) String trackingNumber) {
    }
}

package com.bookstore.sales.api;

import java.time.LocalDate;

/**
 * A discount coupon (ORD-13).
 *
 * @param code    the code, in capitals, for example {@code KITAP10}
 * @param percent the discount on the price of the books, in percent
 * @param lastDay the last day it can be used, a day in the store's time zone (Istanbul)
 * @param active  {@code false} if the administrator switched it off
 * @param usable  {@code true} if a customer can use it today
 */
public record CouponView(String code, int percent, LocalDate lastDay, boolean active, boolean usable) {
}

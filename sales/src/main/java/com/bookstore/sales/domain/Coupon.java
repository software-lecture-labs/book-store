package com.bookstore.sales.domain;

import com.bookstore.shared.kernel.error.ConflictException;
import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.money.Money;
import com.bookstore.shared.kernel.validation.Guard;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A discount code the administrator hands out, for example {@code KITAP10} for 10 % off (ORD-13).
 *
 * <p>A coupon takes a percentage off the price of the books; the shipping cost is not discounted.
 * It can be used until the end of its last day in the store's time zone ({@link StoreCalendar}) and
 * while the administrator keeps it active.
 */
public final class Coupon {

    /** Error code for a code that does not exist, has expired or was switched off. */
    public static final String INVALID = "coupon.invalid";

    /** Error code for a new coupon whose code another coupon already has. */
    public static final String CODE_TAKEN = "coupon.code-taken";

    /** The shortest code: 36<sup>6</sup>, about two billion, codes are too many to guess. */
    public static final int CODE_MIN_LENGTH = 6;

    /** The longest code. */
    public static final int CODE_MAX_LENGTH = 20;

    /** The largest discount, in percent. */
    public static final int MAX_PERCENT = 90;

    private static final Pattern CODE = Pattern.compile("[A-Z0-9-]{" + CODE_MIN_LENGTH + "," + CODE_MAX_LENGTH + "}");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final String code;
    private final int percent;
    private final LocalDate lastDay;
    private boolean active;

    private Coupon(String code, int percent, LocalDate lastDay, boolean active) {
        this.code = normalise(code);
        this.percent = Guard.requireBetween(percent, 1, MAX_PERCENT, "percent");
        this.lastDay = Guard.requireNonNull(lastDay, "lastDay");
        this.active = active;
    }

    /**
     * Creates an active coupon.
     *
     * @param code    6 to 20 letters, digits or hyphens; stored in capitals
     * @param percent the discount, from 1 to {@value #MAX_PERCENT}
     * @param lastDay the last day it can be used
     * @return the coupon, not yet stored
     */
    public static Coupon create(String code, int percent, LocalDate lastDay) {
        return new Coupon(code, percent, lastDay, true);
    }

    /**
     * Reconstitutes a coupon loaded from storage.
     *
     * @param code    the code
     * @param percent the discount
     * @param lastDay the last day it can be used
     * @param active  whether the administrator keeps it on
     * @return the coupon
     */
    public static Coupon reconstitute(String code, int percent, LocalDate lastDay, boolean active) {
        return new Coupon(code, percent, lastDay, active);
    }

    /**
     * Brings a code as a customer typed it into the stored form: trimmed and in capitals.
     *
     * @param code the code as typed
     * @return the code
     * @throws com.bookstore.shared.kernel.error.ValidationException if it is not 6 to 20 letters, digits or hyphens
     */
    public static String normalise(String code) {
        return Guard.requireMatches(Guard.requireText(code, "couponCode", CODE_MAX_LENGTH).toUpperCase(Locale.ROOT),
                CODE, "couponCode",
                "must be " + CODE_MIN_LENGTH + " to " + CODE_MAX_LENGTH + " letters, digits or hyphens");
    }

    /**
     * Tells whether the coupon can be used now: until midnight in Istanbul at the end of its last
     * day, whatever time zone the clock runs in.
     *
     * @param clock the clock giving the current moment
     * @return {@code true} if it is active and its last day has not passed in the store's time zone
     */
    public boolean isUsable(Clock clock) {
        return active && !StoreCalendar.today(clock).isAfter(lastDay);
    }

    /**
     * Checks that the coupon can be used today.
     *
     * @param clock the clock giving today's date
     * @throws RuleViolationException if it expired or was switched off
     */
    public void requireUsable(Clock clock) {
        if (!isUsable(clock)) {
            throw invalid(code);
        }
    }

    /**
     * Works out the discount on the price of the books.
     *
     * @param subtotal the price of the books
     * @return the amount taken off, rounded to the cent
     */
    public Money discountOn(Money subtotal) {
        return subtotal.times(BigDecimal.valueOf(percent).divide(HUNDRED));
    }

    /** Lets customers use the coupon again. */
    public void activate() {
        active = true;
    }

    /** Stops customers from using the coupon; orders that used it keep their discount. */
    public void deactivate() {
        active = false;
    }

    /**
     * Returns the error for a new coupon whose code is already used.
     *
     * @param code the code
     * @return the error
     */
    public static ConflictException codeTaken(String code) {
        return new ConflictException(CODE_TAKEN, "The coupon code " + code + " is already used");
    }

    /**
     * Returns the error for a code that cannot be used.
     *
     * @param code the code
     * @return the error
     */
    public static RuleViolationException invalid(String code) {
        return new RuleViolationException(INVALID, "The coupon " + code + " does not exist, has expired or is off");
    }

    /** @return the code, in capitals */
    public String code() {
        return code;
    }

    /** @return the discount, in percent */
    public int percent() {
        return percent;
    }

    /** @return the last day the coupon can be used */
    public LocalDate lastDay() {
        return lastDay;
    }

    /** @return {@code true} unless the administrator switched it off */
    public boolean isActive() {
        return active;
    }

    @Override
    public String toString() {
        return "Coupon[" + code + ", " + percent + "%, until " + lastDay + (active ? "" : ", off") + "]";
    }
}

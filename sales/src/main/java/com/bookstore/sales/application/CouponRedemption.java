package com.bookstore.sales.application;

import com.bookstore.sales.domain.Coupon;
import com.bookstore.sales.domain.CouponAttempts;
import com.bookstore.sales.domain.CouponRepository;
import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.error.TooManyAttemptsException;
import com.bookstore.shared.kernel.error.ValidationException;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.transaction.TransactionRunner;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Looks up a coupon code a customer typed at checkout, and stops a customer who tries too many
 * codes (ORD-13): every try counts, and after {@value #MAX_ATTEMPTS} in {@link #WINDOW} the next
 * ones are refused with {@code coupon.too-many-attempts} (HTTP 429) until older tries leave the
 * window. With codes of at least six characters this makes guessing hopeless.
 *
 * <p>Each try is recorded and committed before it is counted, so tries sent in parallel see one
 * another and cannot slip past the limit together.
 */
@ApplicationScoped
public class CouponRedemption {

    /** Error code for a customer who tried too many codes in a short time. */
    public static final String TOO_MANY_ATTEMPTS = "coupon.too-many-attempts";

    /** How many codes a customer may try in {@link #WINDOW}. */
    public static final int MAX_ATTEMPTS = 10;

    /** The window in which tries are counted. */
    public static final Duration WINDOW = Duration.ofMinutes(15);

    private final CouponRepository coupons;
    private final CouponAttempts attempts;
    private final TransactionRunner transactions;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param coupons      the coupons
     * @param attempts     the codes customers tried
     * @param transactions runs work in a transaction
     * @param clock        the clock giving the current moment
     */
    @Inject
    public CouponRedemption(CouponRepository coupons, CouponAttempts attempts, TransactionRunner transactions,
                            Clock clock) {
        this.coupons = coupons;
        this.attempts = attempts;
        this.transactions = transactions;
        this.clock = clock;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected CouponRedemption() {
        this(null, null, null, null);
    }

    /**
     * Finds the coupon for a code a customer typed. Call it outside the order's transaction, so the
     * try stays recorded when the order fails.
     *
     * @param customerId the customer
     * @param typedCode  the code as typed; case does not matter
     * @return the coupon, usable now
     * @throws TooManyAttemptsException {@code coupon.too-many-attempts} after too many tries
     * @throws RuleViolationException   {@code coupon.invalid} if no usable coupon has the code
     */
    public Coupon redeem(CustomerId customerId, String typedCode) {
        Instant now = clock.instant();
        Instant since = now.minus(WINDOW);
        transactions.run(() -> {
            attempts.forgetBefore(since);
            attempts.record(customerId, now);
        });
        if (transactions.inTransaction(() -> attempts.countSince(customerId, since)) > MAX_ATTEMPTS) {
            throw new TooManyAttemptsException(TOO_MANY_ATTEMPTS,
                    "Customer " + customerId + " tried more than " + MAX_ATTEMPTS + " coupon codes in " + WINDOW);
        }
        String code = normaliseOrInvalid(typedCode);
        Coupon coupon = transactions.inTransaction(() -> coupons.findByCode(code))
                .orElseThrow(() -> Coupon.invalid(code));
        coupon.requireUsable(clock);
        return coupon;
    }

    /**
     * Turns a code a customer typed into the stored form; a code that could never exist is reported
     * like an unknown one, so the answer tells nothing about the format.
     *
     * @param code the code as typed
     * @return the code in capitals
     * @throws RuleViolationException {@code coupon.invalid} if it is not a well-formed code
     */
    static String normaliseOrInvalid(String code) {
        try {
            return Coupon.normalise(code);
        } catch (ValidationException e) {
            throw Coupon.invalid(String.valueOf(code));
        }
    }
}

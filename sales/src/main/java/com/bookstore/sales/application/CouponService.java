package com.bookstore.sales.application;

import com.bookstore.sales.api.CouponFacade;
import com.bookstore.sales.api.CouponView;
import com.bookstore.sales.domain.Coupon;
import com.bookstore.sales.domain.CouponRepository;
import com.bookstore.shared.kernel.error.ConflictException;
import com.bookstore.shared.kernel.error.NotFoundException;
import com.bookstore.shared.kernel.error.ValidationException;
import com.bookstore.shared.kernel.transaction.TransactionRunner;
import com.bookstore.shared.kernel.validation.Guard;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Checks and manages discount coupons (ORD-13).
 */
@ApplicationScoped
public class CouponService implements CouponFacade {

    /** Error code for a coupon code that is already used. */
    public static final String CODE_TAKEN = "coupon.code-taken";

    private final CouponRepository coupons;
    private final TransactionRunner transactions;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param coupons      where coupons are stored
     * @param transactions runs work in a transaction
     * @param clock        the clock giving today's date
     */
    @Inject
    public CouponService(CouponRepository coupons, TransactionRunner transactions, Clock clock) {
        this.coupons = coupons;
        this.transactions = transactions;
        this.clock = clock;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected CouponService() {
        this(null, null, null);
    }

    @Override
    public CouponView check(String code) {
        String normalised = normaliseOrInvalid(code);
        Coupon coupon = coupons.findByCode(normalised).orElseThrow(() -> Coupon.invalid(normalised));
        coupon.requireUsable(clock);
        return viewOf(coupon);
    }

    @Override
    public List<CouponView> coupons() {
        return coupons.findAll().stream().map(this::viewOf).toList();
    }

    @Override
    public CouponView create(String code, int percent, LocalDate lastDay) {
        Guard.requireNonNull(lastDay, "lastDay");
        Guard.require(!lastDay.isBefore(LocalDate.now(clock)), "lastDay", "must not be in the past");
        Coupon coupon = Coupon.create(code, percent, lastDay);
        return transactions.inTransaction(() -> {
            if (coupons.exists(coupon.code())) {
                throw new ConflictException(CODE_TAKEN, "The coupon code " + coupon.code() + " is already used");
            }
            return viewOf(coupons.save(coupon));
        });
    }

    @Override
    public CouponView setActive(String code, boolean active) {
        String normalised = Coupon.normalise(code);
        return transactions.inTransaction(() -> {
            Coupon coupon = coupons.findByCode(normalised).orElseThrow(() -> new NotFoundException("Coupon", normalised));
            if (active) {
                coupon.activate();
            } else {
                coupon.deactivate();
            }
            return viewOf(coupons.save(coupon));
        });
    }

    /**
     * Turns a code a customer typed into the stored form; a code that could never exist is reported
     * like an unknown one.
     */
    static String normaliseOrInvalid(String code) {
        try {
            return Coupon.normalise(code);
        } catch (ValidationException e) {
            throw Coupon.invalid(String.valueOf(code));
        }
    }

    private CouponView viewOf(Coupon coupon) {
        return new CouponView(coupon.code(), coupon.percent(), coupon.lastDay(), coupon.isActive(),
                coupon.isUsable(clock));
    }
}

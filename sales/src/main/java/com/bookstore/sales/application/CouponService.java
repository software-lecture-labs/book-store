package com.bookstore.sales.application;

import com.bookstore.sales.api.CouponFacade;
import com.bookstore.sales.api.CouponView;
import com.bookstore.sales.domain.Coupon;
import com.bookstore.sales.domain.CouponRepository;
import com.bookstore.sales.domain.StoreCalendar;
import com.bookstore.shared.kernel.error.NotFoundException;
import com.bookstore.shared.kernel.transaction.TransactionRunner;
import com.bookstore.shared.kernel.validation.Guard;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * The administrator's discount coupons (ORD-13, ADM-10). Customers use them through
 * {@link CouponRedemption} at checkout.
 */
@ApplicationScoped
public class CouponService implements CouponFacade {

    private final CouponRepository coupons;
    private final TransactionRunner transactions;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param coupons      where coupons are stored
     * @param transactions runs work in a transaction
     * @param clock        the clock giving the current moment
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
    public List<CouponView> coupons() {
        return coupons.findAll().stream().map(this::viewOf).toList();
    }

    @Override
    public CouponView create(String code, int percent, LocalDate lastDay) {
        Guard.requireNonNull(lastDay, "lastDay");
        Guard.require(!lastDay.isBefore(StoreCalendar.today(clock)), "lastDay", "must not be in the past");
        Coupon coupon = Coupon.create(code, percent, lastDay);
        // No "does it exist?" check first: the database refuses a duplicate code, so two
        // administrators creating the same code at once cannot both succeed (coupon.code-taken).
        return transactions.inTransaction(() -> viewOf(coupons.add(coupon)));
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
            return viewOf(coupons.update(coupon));
        });
    }

    private CouponView viewOf(Coupon coupon) {
        return new CouponView(coupon.code(), coupon.percent(), coupon.lastDay(), coupon.isActive(),
                coupon.isUsable(clock));
    }
}

package com.bookstore.sales.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.sales.domain.Coupon;
import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.error.TooManyAttemptsException;
import com.bookstore.shared.kernel.identity.CustomerId;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class CouponRedemptionTest {

    private final SalesShop shop = new SalesShop();
    private final CustomerId ayse = CustomerId.of(1);
    private final CustomerId mehmet = CustomerId.of(2);

    @Test
    void findsAUsableCouponWhateverTheCase() {
        shop.coupons.create("KITAP10", 10, LocalDate.of(2026, 12, 31));

        assertThat(shop.redemption.redeem(ayse, " kitap10 ").percent()).isEqualTo(10);
    }

    @Test
    void anUnknownMalformedExpiredOrSwitchedOffCodeIsInvalid() {
        shop.coupons.create("DUNKU-KOD", 10, LocalDate.of(2026, 11, 14));
        shop.coupons.create("KAPALI", 10, LocalDate.of(2026, 12, 31));
        shop.coupons.setActive("KAPALI", false);
        CouponRedemption tomorrow = new CouponRedemption(shop.couponRepository, shop.couponAttempts,
                shop.transactions, Clock.offset(SalesShop.CLOCK, Duration.ofDays(1)));

        for (String code : new String[] {"YOKKOD", "x", "a b", null, "KAPALI"}) {
            assertThatThrownBy(() -> shop.redemption.redeem(ayse, code))
                    .isInstanceOfSatisfying(RuleViolationException.class,
                            e -> assertThat(e.code()).isEqualTo(Coupon.INVALID));
        }
        assertThatThrownBy(() -> tomorrow.redeem(ayse, "DUNKU-KOD"))
                .isInstanceOfSatisfying(RuleViolationException.class, e -> assertThat(e.code()).isEqualTo(Coupon.INVALID));
    }

    @Test
    void aCustomerWhoTriesTooManyCodesHasToWait() {
        shop.coupons.create("KITAP10", 10, LocalDate.of(2026, 12, 31));
        for (int i = 0; i < CouponRedemption.MAX_ATTEMPTS; i++) {
            String guess = "TAHMIN" + i;
            assertThatThrownBy(() -> shop.redemption.redeem(ayse, guess)).isInstanceOf(RuleViolationException.class);
        }

        // Even the right code is refused now: otherwise the answer would still tell a guess apart.
        assertThatThrownBy(() -> shop.redemption.redeem(ayse, "KITAP10"))
                .isInstanceOfSatisfying(TooManyAttemptsException.class,
                        e -> assertThat(e.code()).isEqualTo(CouponRedemption.TOO_MANY_ATTEMPTS));
        // Somebody else is not affected.
        assertThat(shop.redemption.redeem(mehmet, "KITAP10").code()).isEqualTo("KITAP10");

        // Once the window has passed, the customer may try again.
        CouponRedemption later = new CouponRedemption(shop.couponRepository, shop.couponAttempts, shop.transactions,
                Clock.offset(SalesShop.CLOCK, CouponRedemption.WINDOW.plusSeconds(1)));
        assertThat(later.redeem(ayse, "KITAP10").code()).isEqualTo("KITAP10");
    }

    @Test
    void oldTriesAreForgotten() {
        shop.coupons.create("KITAP10", 10, LocalDate.of(2026, 12, 31));
        shop.redemption.redeem(ayse, "KITAP10");
        CouponRedemption later = new CouponRedemption(shop.couponRepository, shop.couponAttempts, shop.transactions,
                Clock.offset(SalesShop.CLOCK, Duration.ofHours(1)));

        later.redeem(mehmet, "KITAP10");

        assertThat(shop.couponAttempts.countSince(ayse, SalesShop.CLOCK.instant().minusSeconds(1))).isZero();
    }
}

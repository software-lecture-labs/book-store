package com.bookstore.sales.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.sales.api.CouponView;
import com.bookstore.sales.domain.Coupon;
import com.bookstore.shared.kernel.error.ConflictException;
import com.bookstore.shared.kernel.error.NotFoundException;
import com.bookstore.shared.kernel.error.ValidationException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class CouponServiceTest {

    private final SalesShop shop = new SalesShop();

    @Test
    void theAdministratorCreatesListsAndSwitchesCouponsOff() {
        CouponView created = shop.coupons.create("kitap10", 10, LocalDate.of(2026, 12, 31));
        shop.coupons.create("YAZ-25", 25, LocalDate.of(2027, 6, 30));

        assertThat(created).isEqualTo(new CouponView("KITAP10", 10, LocalDate.of(2026, 12, 31), true, true));
        assertThat(shop.coupons.coupons()).extracting(CouponView::code).containsExactly("YAZ-25", "KITAP10");

        CouponView off = shop.coupons.setActive("kitap10", false);
        assertThat(off.active()).isFalse();
        assertThat(off.usable()).isFalse();
        assertThat(shop.coupons.setActive("KITAP10", true).usable()).isTrue();
    }

    @Test
    void codesAreUniqueAndTheLastDayIsNotInThePast() {
        shop.coupons.create("KITAP10", 10, LocalDate.of(2026, 12, 31));

        assertThatThrownBy(() -> shop.coupons.create("Kitap10", 20, LocalDate.of(2026, 12, 31)))
                .isInstanceOfSatisfying(ConflictException.class,
                        e -> assertThat(e.code()).isEqualTo(Coupon.CODE_TAKEN));
        assertThat(shop.coupons.coupons()).singleElement().extracting(CouponView::percent).isEqualTo(10);
        assertThatThrownBy(() -> shop.coupons.create("DUNKU-KOD", 10, LocalDate.of(2026, 11, 13)))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> shop.coupons.create("TARIHSIZ", 10, null)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> shop.coupons.create("KISA", 10, LocalDate.of(2026, 12, 31)))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> shop.coupons.setActive("YOKKOD", false)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void todayIsTheDayInIstanbul() {
        // 22:00 UTC on 1 December is already 2 December in Istanbul.
        CouponService lateEvening = new CouponService(shop.couponRepository, shop.transactions,
                Clock.fixed(Instant.parse("2026-12-01T22:00:00Z"), ZoneOffset.UTC));

        assertThatThrownBy(() -> lateEvening.create("ARALIK-1", 10, LocalDate.of(2026, 12, 1)))
                .isInstanceOf(ValidationException.class);
        assertThat(lateEvening.create("ARALIK-2", 10, LocalDate.of(2026, 12, 2)).usable()).isTrue();
    }
}

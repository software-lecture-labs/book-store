package com.bookstore.sales.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.sales.api.CouponView;
import com.bookstore.sales.domain.Coupon;
import com.bookstore.shared.kernel.error.ConflictException;
import com.bookstore.shared.kernel.error.NotFoundException;
import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.error.ValidationException;

import java.time.LocalDate;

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
                        e -> assertThat(e.code()).isEqualTo(CouponService.CODE_TAKEN));
        assertThatThrownBy(() -> shop.coupons.create("DUN", 10, LocalDate.of(2026, 11, 13)))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> shop.coupons.create("TARIHSIZ", 10, null)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> shop.coupons.setActive("YOK", false)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void aCustomerChecksACodeBeforeOrdering() {
        shop.coupons.create("KITAP10", 10, LocalDate.of(2026, 12, 31));

        assertThat(shop.coupons.check(" kitap10").percent()).isEqualTo(10);
        shop.coupons.setActive("KITAP10", false);
        for (String code : new String[] {"KITAP10", "YOK", "a b", null}) {
            assertThatThrownBy(() -> shop.coupons.check(code))
                    .isInstanceOfSatisfying(RuleViolationException.class,
                            e -> assertThat(e.code()).isEqualTo(Coupon.INVALID));
        }
    }
}

package com.bookstore.sales.domain;

import static com.bookstore.shared.kernel.testing.TestClock.CLOCK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.error.ValidationException;
import com.bookstore.shared.kernel.money.Money;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class CouponTest {

    /** The test clock's day is 2026-11-14. */
    private final Coupon coupon = Coupon.create(" kitap10 ", 10, LocalDate.of(2026, 11, 14));

    @Test
    void theCodeIsKeptInCapitals() {
        assertThat(coupon.code()).isEqualTo("KITAP10");
        assertThat(Coupon.normalise("yaz-25")).isEqualTo("YAZ-25");
        assertThatThrownBy(() -> Coupon.normalise("ab")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> Coupon.normalise("İNDİRİM")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> Coupon.normalise("KITAP 10")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> Coupon.normalise("X".repeat(21))).isInstanceOf(ValidationException.class);
    }

    @Test
    void thePercentageIsBetweenOneAndNinety() {
        assertThatThrownBy(() -> Coupon.create("SIFIR", 0, LocalDate.of(2026, 12, 1)))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> Coupon.create("BEDAVA", 100, LocalDate.of(2026, 12, 1)))
                .isInstanceOf(ValidationException.class);
        assertThat(Coupon.create("COK", Coupon.MAX_PERCENT, LocalDate.of(2026, 12, 1)).percent()).isEqualTo(90);
    }

    @Test
    void takesItsPercentageRoundedToTheCent() {
        assertThat(coupon.discountOn(Money.of("245.50"))).isEqualTo(Money.of("24.55"));
        assertThat(Coupon.create("UCTE", 33, LocalDate.of(2026, 12, 1)).discountOn(Money.of("10.01")))
                .isEqualTo(Money.of("3.30"));
    }

    @Test
    void canBeUsedUntilTheEndOfItsLastDayWhileActive() {
        assertThat(coupon.isUsable(CLOCK)).isTrue();
        coupon.requireUsable(CLOCK);
        assertThat(coupon.isUsable(Clock.offset(CLOCK, Duration.ofDays(1)))).isFalse();
        assertThatThrownBy(() -> coupon.requireUsable(Clock.offset(CLOCK, Duration.ofDays(1))))
                .isInstanceOfSatisfying(RuleViolationException.class, e -> assertThat(e.code()).isEqualTo(Coupon.INVALID));

        coupon.deactivate();
        assertThat(coupon.isUsable(CLOCK)).isFalse();
        coupon.activate();
        assertThat(coupon.isActive()).isTrue();
        assertThat(coupon).hasToString("Coupon[KITAP10, 10%, until 2026-11-14]");
    }
}

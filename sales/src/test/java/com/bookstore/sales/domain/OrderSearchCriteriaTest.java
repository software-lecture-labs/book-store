package com.bookstore.sales.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.shared.kernel.error.ValidationException;

import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/** The administrator's order filters (ADM-11): days are store days in Istanbul. */
class OrderSearchCriteriaTest {

    private static final LocalDate NOV_14 = LocalDate.parse("2026-11-14");

    @Test
    void aDayRunsFromMidnightToMidnightInIstanbul() {
        OrderSearchCriteria criteria = OrderSearchCriteria.forStoreDays(OrderStatus.PAID, NOV_14, NOV_14, "bs-2026");

        assertThat(criteria.fromInclusive()).isEqualTo(Instant.parse("2026-11-13T21:00:00Z"));
        assertThat(criteria.untilExclusive()).isEqualTo(Instant.parse("2026-11-14T21:00:00Z"));
        assertThat(criteria.status()).isEqualTo(OrderStatus.PAID);
        assertThat(criteria.orderNumber()).isEqualTo("BS-2026");
    }

    @Test
    void everyFilterMayBeLeftOut() {
        OrderSearchCriteria criteria = OrderSearchCriteria.forStoreDays(null, null, null, " ");

        assertThat(criteria.fromInclusive()).isNull();
        assertThat(criteria.untilExclusive()).isNull();
        assertThat(criteria.orderNumber()).isNull();
        assertThat(OrderSearchCriteria.forStoreDays(null, NOV_14, null, null).untilExclusive()).isNull();
    }

    @Test
    void theRangeNeverRunsBackwards() {
        assertThatThrownBy(() -> OrderSearchCriteria.forStoreDays(null, NOV_14, NOV_14.minusDays(1), null))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> new OrderSearchCriteria(null, Instant.parse("2026-11-14T21:00:00Z"),
                Instant.parse("2026-11-13T21:00:00Z"), null)).isInstanceOf(ValidationException.class);
    }

    @Test
    void yearsOutsideTheCalendarAreRejected() {
        assertThatThrownBy(() -> OrderSearchCriteria.forStoreDays(null, LocalDate.of(10_000, 1, 1), null, null))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> OrderSearchCriteria.forStoreDays(null, null, LocalDate.of(0, 12, 31), null))
                .isInstanceOf(ValidationException.class);
    }
}

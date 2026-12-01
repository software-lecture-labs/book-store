package com.bookstore.sales.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.error.ValidationException;
import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.money.Money;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** The rules of a sales report's period and its days in Istanbul (ADM-12). */
class SalesPeriodTest {

    private static final LocalDate NOV_1 = LocalDate.parse("2026-11-01");

    @Test
    void daysAreIstanbulDaysWhateverTheServerClockSays() {
        // 22:30 UTC on 14 November is already 01:30 on 15 November in Istanbul.
        Clock utcLateEvening = Clock.fixed(Instant.parse("2026-11-14T22:30:00Z"), ZoneOffset.UTC);

        SalesPeriod period = SalesPeriod.of(null, null, utcLateEvening);

        assertThat(period.to()).isEqualTo(LocalDate.parse("2026-11-15"));
        assertThat(period.from()).isEqualTo(LocalDate.parse("2026-10-17"));
        assertThat(period.days()).hasSize(SalesPeriod.DEFAULT_DAYS);
        assertThat(period.fromInclusive()).isEqualTo(Instant.parse("2026-10-16T21:00:00Z"));
        assertThat(period.untilExclusive()).isEqualTo(Instant.parse("2026-11-15T21:00:00Z"));
        assertThat(StoreDays.today(utcLateEvening)).isEqualTo(LocalDate.parse("2026-11-15"));
        assertThat(StoreDays.dayOf(Instant.parse("2026-11-14T20:59:59Z"))).isEqualTo(LocalDate.parse("2026-11-14"));
    }

    @Test
    void aMissingFirstDayCountsBackFromTheLastDay() {
        SalesPeriod period = SalesPeriod.of(null, LocalDate.parse("2026-03-10"), Clock.systemUTC());

        assertThat(period.from()).isEqualTo(LocalDate.parse("2026-02-09"));
    }

    @Test
    void aSingleDayIsAPeriod() {
        SalesPeriod period = new SalesPeriod(NOV_1, NOV_1);

        assertThat(period.days()).containsExactly(NOV_1);
        assertThat(period.untilExclusive()).isEqualTo(Instant.parse("2026-11-01T21:00:00Z"));
    }

    @Test
    void aPeriodNeverRunsBackwards() {
        assertThatThrownBy(() -> new SalesPeriod(NOV_1, NOV_1.minusDays(1)))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        e -> assertThat(e.code()).isEqualTo(SalesPeriod.REVERSED));
    }

    @Test
    void aPeriodSpansAtMostOneLeapYear() {
        LocalDate first = LocalDate.parse("2024-01-01");

        assertThat(new SalesPeriod(first, first.plusDays(SalesPeriod.MAX_DAYS - 1L)).days())
                .hasSize(SalesPeriod.MAX_DAYS);
        assertThatThrownBy(() -> new SalesPeriod(first, first.plusDays(SalesPeriod.MAX_DAYS)))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        e -> assertThat(e.code()).isEqualTo(SalesPeriod.TOO_LONG));
    }

    @Test
    void yearsOutsideTheCalendarAreRejected() {
        assertThatThrownBy(() -> new SalesPeriod(LocalDate.of(0, 12, 31), NOV_1))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> new SalesPeriod(NOV_1, LocalDate.of(10_000, 1, 1)))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> new SalesPeriod(null, NOV_1)).isInstanceOf(ValidationException.class);
    }

    @Test
    void hoursAddUpIntoIstanbulDaysWithEmptyDaysKept() {
        SalesPeriod period = new SalesPeriod(LocalDate.parse("2026-11-13"), LocalDate.parse("2026-11-15"));
        List<SalesReportData.HourlySales> hours = List.of(
                hour("2026-11-13T20:00:00Z", "10", 1, 1),   // 23:00 on the 13th in Istanbul
                hour("2026-11-13T21:00:00Z", "20", 2, 3),   // 00:00 on the 14th
                hour("2026-11-14T09:00:00Z", "5.50", 1, 1),  // 12:00 on the 14th
                hour("2026-11-15T21:00:00Z", "99", 9, 9));  // 00:00 on the 16th, outside the period

        List<SalesReportData.DailySales> days = new SalesReportData(hours, List.of(), List.of()).dailyIn(period);

        assertThat(days).containsExactly(
                new SalesReportData.DailySales(LocalDate.parse("2026-11-13"), Money.of("10"), 1, 1),
                new SalesReportData.DailySales(LocalDate.parse("2026-11-14"), Money.of("25.50"), 3, 4),
                new SalesReportData.DailySales(LocalDate.parse("2026-11-15"), Money.ZERO, 0, 0));
    }

    @Test
    void anHourStartsOnTheHour() {
        assertThatThrownBy(() -> hour("2026-11-13T20:30:00Z", "10", 1, 1)).isInstanceOf(ValidationException.class);
    }

    @Test
    void theReportKeepsItsOwnCopiesOfTheLists() {
        List<SalesReportData.BookSales> books = new ArrayList<>(List.of(
                new SalesReportData.BookSales(BookId.of(1), "Dune", 2, Money.of("200"))));
        SalesReportData data = new SalesReportData(List.of(), books, books);

        books.clear();

        assertThat(data.bestSelling()).hasSize(1);
        assertThat(data.leastSelling()).hasSize(1);
    }

    private static SalesReportData.HourlySales hour(String start, String revenue, long orders, long units) {
        return new SalesReportData.HourlySales(Instant.parse(start), Money.of(revenue), orders, units);
    }
}

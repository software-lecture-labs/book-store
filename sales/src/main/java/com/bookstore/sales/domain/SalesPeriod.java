package com.bookstore.sales.domain;

import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.validation.Guard;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * The days a sales report covers (ADM-12): store days in Istanbul ({@link StoreDays}), both ends
 * included. A period never runs backwards and never spans more than {@value #MAX_DAYS} days, so no
 * caller, whether the admin page or a hand-written request, can ask the database for an unbounded
 * report.
 *
 * @param from the first day
 * @param to   the last day
 */
public record SalesPeriod(LocalDate from, LocalDate to) {

    /** The longest period: one leap year. */
    public static final int MAX_DAYS = 366;

    /** The period shown when the administrator does not pick one. */
    public static final int DEFAULT_DAYS = 30;

    /** Error code of a period whose last day comes before its first. */
    public static final String REVERSED = "sales-report.period-reversed";

    /** Error code of a period longer than {@value #MAX_DAYS} days. */
    public static final String TOO_LONG = "sales-report.period-too-long";

    private static final LocalDate EARLIEST = LocalDate.of(1, 1, 1);
    private static final LocalDate LATEST = LocalDate.of(9999, 12, 31);

    /**
     * Checks the rules of a period.
     *
     * @throws RuleViolationException {@link #REVERSED} or {@link #TOO_LONG}
     */
    public SalesPeriod {
        Guard.requireNonNull(from, "from");
        Guard.requireNonNull(to, "to");
        Guard.require(!from.isBefore(EARLIEST) && !from.isAfter(LATEST), "from", "year must be between 1 and 9999");
        Guard.require(!to.isBefore(EARLIEST) && !to.isAfter(LATEST), "to", "year must be between 1 and 9999");
        if (to.isBefore(from)) {
            throw new RuleViolationException(REVERSED, "The period ends before it starts");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAYS) {
            throw new RuleViolationException(TOO_LONG, "A sales report covers at most " + MAX_DAYS + " days");
        }
    }

    /**
     * Returns the period an administrator asked for, filling in what they left out: the last day
     * defaults to today in Istanbul, the first day to {@value #DEFAULT_DAYS} days up to the last.
     *
     * @param from  the first day, or {@code null}
     * @param to    the last day, or {@code null}
     * @param clock the clock giving today
     * @return the period
     * @throws RuleViolationException {@link #REVERSED} or {@link #TOO_LONG}
     */
    public static SalesPeriod of(LocalDate from, LocalDate to, Clock clock) {
        LocalDate last = to != null ? to : StoreDays.today(clock);
        LocalDate first = from != null ? from : last.minusDays(DEFAULT_DAYS - 1L);
        return new SalesPeriod(first, last);
    }

    /**
     * Returns the moment the period starts.
     *
     * @return midnight in Istanbul at the start of {@link #from()}
     */
    public Instant fromInclusive() {
        return StoreDays.startOf(from);
    }

    /**
     * Returns the first moment after the period.
     *
     * @return midnight in Istanbul at the end of {@link #to()}
     */
    public Instant untilExclusive() {
        return StoreDays.startOf(to.plusDays(1));
    }

    /**
     * Returns every day of the period.
     *
     * @return the days, oldest first
     */
    public List<LocalDate> days() {
        return from.datesUntil(to.plusDays(1)).toList();
    }
}

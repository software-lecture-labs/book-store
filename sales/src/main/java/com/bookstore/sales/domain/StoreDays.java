package com.bookstore.sales.domain;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The store's calendar days. A date an administrator picks or reads is a day in Istanbul, whatever
 * time zone the server's clock runs in. The server usually runs on UTC, three hours behind, so an
 * order placed at 01:30 in Istanbul belongs to that Istanbul day, not to the UTC day before.
 */
public final class StoreDays {

    /** The store's time zone. Türkiye keeps UTC+3 all year. */
    public static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");

    private StoreDays() {
    }

    /**
     * Returns today's date in the store's time zone.
     *
     * @param clock the clock giving the current moment
     * @return the date in Istanbul now
     */
    public static LocalDate today(Clock clock) {
        return LocalDate.ofInstant(clock.instant(), ZONE);
    }

    /**
     * Returns the moment a store day begins.
     *
     * @param day the day
     * @return midnight in Istanbul at the start of that day
     */
    public static Instant startOf(LocalDate day) {
        return day.atStartOfDay(ZONE).toInstant();
    }

    /**
     * Returns the store day a moment falls on.
     *
     * @param instant the moment
     * @return its date in Istanbul
     */
    public static LocalDate dayOf(Instant instant) {
        return LocalDate.ofInstant(instant, ZONE);
    }
}

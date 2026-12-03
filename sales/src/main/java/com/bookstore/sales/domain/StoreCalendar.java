package com.bookstore.sales.domain;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The store's calendar: dates such as a coupon's last day are days in Istanbul, whatever time zone
 * the server's clock runs in (ORD-13). The server usually runs on UTC, three hours behind, so
 * {@code LocalDate.now(clock)} would let a coupon live on until 02:59 the next morning.
 */
public final class StoreCalendar {

    /** The store's time zone. Türkiye keeps UTC+3 all year. */
    public static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");

    private StoreCalendar() {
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
}

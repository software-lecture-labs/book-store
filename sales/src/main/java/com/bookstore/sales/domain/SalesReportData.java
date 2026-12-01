package com.bookstore.sales.domain;

import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.money.Money;
import com.bookstore.shared.kernel.validation.Guard;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Settled sales of a period as the order repository reads them (ADM-12): paid, shipped and
 * delivered orders; created and cancelled ones never count. The repository reads every part in one
 * statement, so the totals and the rankings come from the same moment.
 *
 * <p>Totals come per UTC hour rather than per day: the store's days are Istanbul days, Istanbul's
 * offset is a whole number of hours, so every hour falls inside one store day and
 * {@link #dailyIn(SalesPeriod)} can sum them up without asking the database about time zones.
 *
 * @param hourly       order totals per hour with sales, in any order
 * @param bestSelling  up to {@value #RANKING_SIZE} books, most copies first
 * @param leastSelling up to {@value #RANKING_SIZE} books with sales, fewest copies first
 */
public record SalesReportData(List<HourlySales> hourly, List<BookSales> bestSelling, List<BookSales> leastSelling) {

    /** Maximum number of books in either ranking. */
    public static final int RANKING_SIZE = 5;

    /** Copies the lists. */
    public SalesReportData {
        hourly = List.copyOf(hourly);
        bestSelling = List.copyOf(bestSelling);
        leastSelling = List.copyOf(leastSelling);
    }

    /**
     * Sums the hours up into store days, with a zero line for each day without sales.
     *
     * @param period the period the data was read for
     * @return one line per day of the period, oldest first
     */
    public List<DailySales> dailyIn(SalesPeriod period) {
        Map<LocalDate, DailySales> days = new LinkedHashMap<>();
        period.days().forEach(day -> days.put(day, new DailySales(day, Money.ZERO, 0, 0)));
        for (HourlySales hour : hourly) {
            days.computeIfPresent(StoreDays.dayOf(hour.hour()), (day, sum) -> sum.plus(hour));
        }
        return List.copyOf(days.values());
    }

    /**
     * The settled orders placed in one hour.
     *
     * @param hour       the start of the hour
     * @param revenue    what the orders charged, shipping included
     * @param orderCount how many orders
     * @param unitsSold  how many copies
     */
    public record HourlySales(Instant hour, Money revenue, long orderCount, long unitsSold) {

        /** Requires the start of a whole hour. */
        public HourlySales {
            Guard.requireNonNull(hour, "hour");
            Guard.requireNonNull(revenue, "revenue");
            Guard.require(hour.truncatedTo(ChronoUnit.HOURS).equals(hour), "hour", "must start a whole hour");
        }
    }

    /**
     * The settled orders of one store day.
     *
     * @param date       the day in Istanbul
     * @param revenue    what the orders charged, shipping included
     * @param orderCount how many orders
     * @param unitsSold  how many copies
     */
    public record DailySales(LocalDate date, Money revenue, long orderCount, long unitsSold) {

        DailySales plus(HourlySales hour) {
            return new DailySales(date, revenue.plus(hour.revenue()), orderCount + hour.orderCount(),
                    unitsSold + hour.unitsSold());
        }
    }

    /**
     * Sales of one book; shipping belongs to the order, so it is not shared out to books.
     *
     * @param bookId    the book
     * @param title     its title on the order
     * @param unitsSold how many copies
     * @param revenue   what the copies cost
     */
    public record BookSales(BookId bookId, String title, long unitsSold, Money revenue) {
    }
}

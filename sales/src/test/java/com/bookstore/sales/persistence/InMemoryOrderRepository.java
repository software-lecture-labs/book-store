package com.bookstore.sales.persistence;

import com.bookstore.sales.domain.Order;
import com.bookstore.sales.domain.OrderId;
import com.bookstore.sales.domain.OrderLine;
import com.bookstore.sales.domain.OrderNumber;
import com.bookstore.sales.domain.OrderRepository;
import com.bookstore.sales.domain.OrderStatus;
import com.bookstore.sales.domain.SalesPeriod;
import com.bookstore.sales.domain.SalesReportData;
import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.money.Money;
import com.bookstore.shared.kernel.paging.Page;
import com.bookstore.shared.kernel.paging.PageRequest;
import com.bookstore.shared.kernel.testing.InMemoryStore;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/** Orders in a map. Lists are sorted newest first. */
public class InMemoryOrderRepository extends InMemoryStore<OrderId, Order> implements OrderRepository {

    /** Creates an empty repository. */
    public InMemoryOrderRepository() {
        super(OrderId::new);
    }

    @Override
    protected Order copyOf(Order order) {
        return Order.reconstitute(order.id(), order.version(), order.number(), order.customerId(), order.lines(),
                order.shippingAddress(), order.paymentMethod(), order.shippingCost(), order.status(), order.placedAt(),
                order.statusChangedAt());
    }

    private static final Comparator<Order> NEWEST_FIRST =
            Comparator.comparing(Order::placedAt).thenComparing(order -> order.id().value()).reversed();

    @Override
    public Optional<Order> findByNumber(OrderNumber number) {
        return all().stream().filter(order -> order.number().equals(number)).findFirst();
    }

    @Override
    public Page<Order> findByCustomerId(CustomerId customerId, PageRequest page) {
        return newestFirst(order -> order.isOwnedBy(customerId), page);
    }

    @Override
    public Page<Order> findAll(PageRequest page) {
        return newestFirst(order -> true, page);
    }

    @Override
    public Page<Order> findByStatus(OrderStatus status, PageRequest page) {
        return newestFirst(order -> order.status() == status, page);
    }

    @Override
    public boolean hasDeliveredBook(CustomerId customerId, BookId bookId) {
        return all().stream().anyMatch(order -> order.isOwnedBy(customerId)
                && order.status() == OrderStatus.DELIVERED
                && order.contains(bookId));
    }

    @Override
    public SalesReportData salesReport(SalesPeriod period) {
        List<Order> settled = all().stream()
                .filter(order -> isSettled(order.status()))
                .filter(order -> !order.placedAt().isBefore(period.fromInclusive())
                        && order.placedAt().isBefore(period.untilExclusive()))
                .toList();
        Map<Instant, HourAccumulator> hours = new HashMap<>();
        Map<BookId, BookAccumulator> books = new HashMap<>();
        for (Order order : settled) {
            hours.computeIfAbsent(order.placedAt().truncatedTo(ChronoUnit.HOURS), ignored -> new HourAccumulator())
                    .add(order);
            order.lines().forEach(line -> books.computeIfAbsent(line.bookId(),
                    ignored -> new BookAccumulator(line.bookTitle())).add(line));
        }

        List<SalesReportData.HourlySales> hourly = hours.entrySet().stream()
                .map(entry -> new SalesReportData.HourlySales(entry.getKey(), entry.getValue().revenue,
                        entry.getValue().orderCount, entry.getValue().unitsSold))
                .toList();
        List<SalesReportData.BookSales> sales = books.entrySet().stream()
                .map(entry -> new SalesReportData.BookSales(entry.getKey(), entry.getValue().title,
                        entry.getValue().unitsSold, entry.getValue().revenue))
                .toList();
        Comparator<SalesReportData.BookSales> fewestFirst = Comparator
                .comparingLong(SalesReportData.BookSales::unitsSold)
                .thenComparing(SalesReportData.BookSales::revenue);
        Comparator<SalesReportData.BookSales> byTitleThenId = Comparator
                .comparing(SalesReportData.BookSales::title)
                .thenComparing(book -> book.bookId().value());
        return new SalesReportData(hourly,
                sales.stream().sorted(fewestFirst.reversed().thenComparing(byTitleThenId))
                        .limit(SalesReportData.RANKING_SIZE).toList(),
                sales.stream().sorted(fewestFirst.thenComparing(byTitleThenId))
                        .limit(SalesReportData.RANKING_SIZE).toList());
    }

    private Page<Order> newestFirst(Predicate<Order> condition, PageRequest page) {
        List<Order> matches = where(condition).stream().sorted(NEWEST_FIRST).toList();
        return Page.fromList(matches, page);
    }

    private static boolean isSettled(OrderStatus status) {
        return status == OrderStatus.PAID || status == OrderStatus.SHIPPED || status == OrderStatus.DELIVERED;
    }

    private static final class HourAccumulator {
        private Money revenue = Money.ZERO;
        private long orderCount;
        private long unitsSold;

        void add(Order order) {
            revenue = revenue.plus(order.total());
            orderCount++;
            unitsSold += order.totalQuantity();
        }
    }

    private static final class BookAccumulator {
        private final String title;
        private Money revenue = Money.ZERO;
        private long unitsSold;

        BookAccumulator(String title) {
            this.title = title;
        }

        void add(OrderLine line) {
            revenue = revenue.plus(line.lineTotal());
            unitsSold += line.quantity();
        }
    }
}

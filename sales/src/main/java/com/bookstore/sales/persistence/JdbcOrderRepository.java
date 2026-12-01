package com.bookstore.sales.persistence;

import com.bookstore.sales.domain.Order;
import com.bookstore.sales.domain.OrderId;
import com.bookstore.sales.domain.OrderLine;
import com.bookstore.sales.domain.OrderNumber;
import com.bookstore.sales.domain.OrderRepository;
import com.bookstore.sales.domain.OrderStatus;
import com.bookstore.sales.domain.PaymentMethod;
import com.bookstore.sales.domain.SalesPeriod;
import com.bookstore.sales.domain.SalesReportData;
import com.bookstore.shared.jdbc.JdbcExecutor;
import com.bookstore.shared.jdbc.RecordRowMapper;
import com.bookstore.shared.jdbc.RowMapper;
import com.bookstore.shared.kernel.address.Address;
import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.money.Money;
import com.bookstore.shared.kernel.paging.Page;
import com.bookstore.shared.kernel.paging.PageRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Stores orders in {@code orders} and their lines in {@code order_lines}. Once placed, only an
 * order's status changes, so an update touches the {@code orders} row only.
 */
@ApplicationScoped
public class JdbcOrderRepository implements OrderRepository {

    private static final String COLUMNS = "o.id, o.version, o.order_number, o.user_id, o.status, o.payment_method, "
            + "o.shipping_cost, o.placed_at, o.status_changed_at, o.ship_recipient, o.ship_phone, o.ship_line, "
            + "o.ship_district, o.ship_city, o.ship_postal_code";
    private static final String NEWEST_FIRST = " ORDER BY o.placed_at DESC, o.id DESC";

    private static final RecordRowMapper<OrderRow> ORDERS = RecordRowMapper.of(OrderRow.class);
    private static final RecordRowMapper<LineRow> LINES = RecordRowMapper.of(LineRow.class);
    private static final RowMapper<ReportRow> REPORT_ROWS = row -> new ReportRow(row.getString("part"),
            row.getObject("sale_day", LocalDate.class), row.getObject("sale_hour", Integer.class),
            row.getObject("book_id", Long.class), row.getString("book_title"), row.getLong("order_count"),
            row.getLong("units_sold"), row.getBigDecimal("revenue"));

    /**
     * One statement, so the totals and the rankings read the same snapshot. Orders are summed per
     * UTC hour; {@link SalesReportData#dailyIn} turns hours into Istanbul days. Every value is a
     * parameter: the statuses and the period for each of the three parts, the ranking size for the
     * two rankings.
     */
    private static final String SALES_REPORT = """
            SELECT 'H' AS part, sale_day, sale_hour, CAST(NULL AS BIGINT) AS book_id,
                   CAST(NULL AS VARCHAR(300)) AS book_title, COUNT(*) AS order_count,
                   SUM(units) AS units_sold, SUM(total) AS revenue
            FROM (SELECT CAST(o.placed_at AS DATE) AS sale_day,
                         CAST(EXTRACT(HOUR FROM o.placed_at) AS INTEGER) AS sale_hour,
                         o.shipping_cost + SUM(l.unit_price * l.quantity) AS total, SUM(l.quantity) AS units
                  FROM orders o JOIN order_lines l ON l.order_id = o.id
                  WHERE o.status IN (?, ?, ?) AND o.placed_at >= ? AND o.placed_at < ?
                  GROUP BY o.id, o.placed_at, o.shipping_cost) settled
            GROUP BY sale_day, sale_hour
            UNION ALL
            SELECT 'B', CAST(NULL AS DATE), CAST(NULL AS INTEGER), book_id, book_title, CAST(NULL AS BIGINT),
                   units_sold, revenue
            FROM (SELECT l.book_id, MAX(l.book_title) AS book_title, SUM(l.quantity) AS units_sold,
                         SUM(l.unit_price * l.quantity) AS revenue
                  FROM order_lines l JOIN orders o ON o.id = l.order_id
                  WHERE o.status IN (?, ?, ?) AND o.placed_at >= ? AND o.placed_at < ?
                  GROUP BY l.book_id
                  ORDER BY units_sold DESC, revenue DESC, book_title, l.book_id
                  LIMIT ?) best
            UNION ALL
            SELECT 'L', CAST(NULL AS DATE), CAST(NULL AS INTEGER), book_id, book_title, CAST(NULL AS BIGINT),
                   units_sold, revenue
            FROM (SELECT l.book_id, MAX(l.book_title) AS book_title, SUM(l.quantity) AS units_sold,
                         SUM(l.unit_price * l.quantity) AS revenue
                  FROM order_lines l JOIN orders o ON o.id = l.order_id
                  WHERE o.status IN (?, ?, ?) AND o.placed_at >= ? AND o.placed_at < ?
                  GROUP BY l.book_id
                  ORDER BY units_sold ASC, revenue ASC, book_title, l.book_id
                  LIMIT ?) least
            """;

    private static final Comparator<SalesReportData.BookSales> BEST_FIRST =
            Comparator.comparingLong(SalesReportData.BookSales::unitsSold).reversed()
                    .thenComparing(SalesReportData.BookSales::revenue, Comparator.reverseOrder())
                    .thenComparing(SalesReportData.BookSales::title)
                    .thenComparing(book -> book.bookId().value());
    private static final Comparator<SalesReportData.BookSales> LEAST_FIRST =
            Comparator.comparingLong(SalesReportData.BookSales::unitsSold)
                    .thenComparing(SalesReportData.BookSales::revenue)
                    .thenComparing(SalesReportData.BookSales::title)
                    .thenComparing(book -> book.bookId().value());

    private final JdbcExecutor jdbc;

    /**
     * Creates the repository.
     *
     * @param jdbc runs the SQL
     */
    @Inject
    public JdbcOrderRepository(JdbcExecutor jdbc) {
        this.jdbc = jdbc;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected JdbcOrderRepository() {
        this(null);
    }

    // ---------------------------------------------------------------- queries

    @Override
    public Optional<Order> findById(OrderId id) {
        return load("SELECT " + COLUMNS + " FROM orders o WHERE o.id = ?", id).stream().findFirst();
    }

    @Override
    public Optional<Order> findByNumber(OrderNumber number) {
        return load("SELECT " + COLUMNS + " FROM orders o WHERE o.order_number = ?", number.value()).stream()
                .findFirst();
    }

    @Override
    public Page<Order> findByCustomerId(CustomerId customerId, PageRequest page) {
        return page(" WHERE o.user_id = ?", page, customerId);
    }

    @Override
    public Page<Order> findAll(PageRequest page) {
        return page("", page);
    }

    @Override
    public Page<Order> findByStatus(OrderStatus status, PageRequest page) {
        return page(" WHERE o.status = ?", page, status);
    }

    @Override
    public SalesReportData salesReport(SalesPeriod period) {
        List<Object> settled = List.of(OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED,
                period.fromInclusive(), period.untilExclusive());
        List<Object> params = new ArrayList<>(settled);
        params.addAll(settled);
        params.add(SalesReportData.RANKING_SIZE);
        params.addAll(settled);
        params.add(SalesReportData.RANKING_SIZE);
        List<ReportRow> rows = jdbc.query(SALES_REPORT, REPORT_ROWS, params.toArray());
        List<SalesReportData.HourlySales> hourly = new ArrayList<>();
        List<SalesReportData.BookSales> best = new ArrayList<>();
        List<SalesReportData.BookSales> least = new ArrayList<>();
        for (ReportRow row : rows) {
            switch (row.part()) {
                case "H" -> hourly.add(row.hourly());
                case "B" -> best.add(row.book());
                default -> least.add(row.book());
            }
        }
        best.sort(BEST_FIRST);
        least.sort(LEAST_FIRST);
        return new SalesReportData(hourly, best, least);
    }

    @Override
    public boolean hasDeliveredBook(CustomerId customerId, BookId bookId) {
        return jdbc.exists("SELECT 1 FROM orders o JOIN order_lines l ON l.order_id = o.id "
                + "WHERE o.user_id = ? AND o.status = ? AND l.book_id = ? LIMIT 1",
                customerId, OrderStatus.DELIVERED, bookId);
    }

    // ---------------------------------------------------------------- commands

    @Override
    public Order save(Order order) {
        if (order.isNew()) {
            insert(order);
        } else {
            jdbc.updateVersioned("Order " + order.number(),
                    "UPDATE orders SET status = ?, status_changed_at = ?, version = version + 1 "
                            + "WHERE id = ? AND version = ?",
                    order.status(), order.statusChangedAt(), order.id(), order.version());
            order.markPersisted(order.id(), order.version() + 1);
        }
        return order;
    }

    private void insert(Order order) {
        Address a = order.shippingAddress();
        long id = jdbc.insert("INSERT INTO orders (order_number, user_id, status, payment_method, shipping_cost, "
                        + "placed_at, status_changed_at, ship_recipient, ship_phone, ship_line, ship_district, ship_city, "
                        + "ship_postal_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                order.number().value(), order.customerId(), order.status(), order.paymentMethod(),
                order.shippingCost(), order.placedAt(), order.statusChangedAt(), a.recipient(), a.phone(), a.line(),
                a.district(), a.city(), a.postalCode());
        order.markPersisted(OrderId.of(id), 0);

        List<Object[]> rows = new ArrayList<>();
        int lineNo = 1;
        for (OrderLine line : order.lines()) {
            rows.add(new Object[] {id, lineNo++, line.bookId(), line.bookTitle(), line.unitPrice(), line.quantity()});
        }
        jdbc.batch("INSERT INTO order_lines (order_id, line_no, book_id, book_title, unit_price, quantity) "
                + "VALUES (?, ?, ?, ?, ?, ?)", rows);
    }

    // ---------------------------------------------------------------- loading

    private Page<Order> page(String where, PageRequest page, Object... params) {
        long total = jdbc.queryForLong("SELECT COUNT(*) FROM orders o" + where, params);
        if (total == 0) {
            return Page.empty(page);
        }
        Object[] pageParams = Stream.concat(Stream.of(params), Stream.of(page.size(), page.offset())).toArray();
        List<Order> orders = load("SELECT " + COLUMNS + " FROM orders o" + where + NEWEST_FIRST + " LIMIT ? OFFSET ?",
                pageParams);
        return new Page<>(orders, page, total);
    }

    private List<Order> load(String sql, Object... params) {
        List<OrderRow> headers = jdbc.query(sql, ORDERS, params);
        if (headers.isEmpty()) {
            return List.of();
        }
        List<Long> ids = headers.stream().map(OrderRow::id).toList();
        Map<Long, List<OrderLine>> lines = jdbc.query("SELECT order_id, line_no, book_id, book_title, unit_price, "
                                + "quantity FROM order_lines WHERE order_id IN (" + JdbcExecutor.placeholders(ids.size())
                                + ") ORDER BY order_id, line_no",
                        LINES, JdbcExecutor.params(ids))
                .stream()
                .collect(Collectors.groupingBy(LineRow::orderId,
                        Collectors.mapping(LineRow::toLine, Collectors.toList())));
        return headers.stream().map(header -> header.toOrder(lines.getOrDefault(header.id(), List.of()))).toList();
    }

    /** One {@code orders} row, read by reflection. */
    private record OrderRow(long id, int version, String orderNumber, long userId, OrderStatus status,
                            PaymentMethod paymentMethod, Money shippingCost, Instant placedAt,
                            Instant statusChangedAt, String shipRecipient, String shipPhone, String shipLine,
                            String shipDistrict, String shipCity, String shipPostalCode) {

        Order toOrder(List<OrderLine> lines) {
            Address address = new Address(shipRecipient, shipPhone, shipLine, shipDistrict, shipCity, shipPostalCode);
            return Order.reconstitute(OrderId.of(id), version, new OrderNumber(orderNumber), CustomerId.of(userId), lines, address, paymentMethod,
                    shippingCost, status, placedAt, statusChangedAt);
        }
    }

    /** One {@code order_lines} row, read by reflection. */
    private record LineRow(long orderId, int lineNo, long bookId, String bookTitle, Money unitPrice, int quantity) {

        OrderLine toLine() {
            return new OrderLine(BookId.of(bookId), bookTitle, unitPrice, quantity);
        }
    }

    /** One row of the sales report: an hour ({@code H}) or a book of the best ({@code B}) or least ({@code L}) ranking. */
    private record ReportRow(String part, LocalDate saleDay, Integer saleHour, Long bookId, String bookTitle,
                             long orderCount, long unitsSold, BigDecimal revenue) {

        SalesReportData.HourlySales hourly() {
            return new SalesReportData.HourlySales(saleDay.atTime(saleHour, 0).toInstant(ZoneOffset.UTC),
                    Money.of(revenue), orderCount, unitsSold);
        }

        SalesReportData.BookSales book() {
            return new SalesReportData.BookSales(BookId.of(bookId), bookTitle, unitsSold, Money.of(revenue));
        }
    }
}

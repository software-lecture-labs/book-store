package com.bookstore.sales.application;

import com.bookstore.catalog.api.StockFacade;
import com.bookstore.sales.api.OrderAdminFacade;
import com.bookstore.sales.api.OrderDetails;
import com.bookstore.sales.api.OrderSummary;
import com.bookstore.sales.api.SalesReport;
import com.bookstore.sales.domain.Order;
import com.bookstore.sales.domain.OrderEventOutbox;
import com.bookstore.sales.domain.OrderNumber;
import com.bookstore.sales.domain.OrderRepository;
import com.bookstore.sales.domain.OrderStatus;
import com.bookstore.sales.domain.SalesPeriod;
import com.bookstore.sales.domain.SalesReportData;
import com.bookstore.shared.kernel.error.ConflictException;
import com.bookstore.shared.kernel.error.NotFoundException;
import com.bookstore.shared.kernel.money.Money;
import com.bookstore.shared.kernel.paging.Page;
import com.bookstore.shared.kernel.paging.PageRequest;
import com.bookstore.shared.kernel.transaction.TransactionRunner;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Order management for administrators (ADM-5): listing every order and moving orders through
 * their statuses. Customers are notified of every change (ORD-9). Also the sales report (ADM-12).
 */
@ApplicationScoped
public class OrderAdminService implements OrderAdminFacade {

    private final OrderRepository orders;
    private final StockFacade stock;
    private final TransactionRunner transactions;
    private final OrderEventOutbox outbox;
    private final OrderEventRelay relay;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param orders       where orders are stored
     * @param stock        the catalog's stock, for returning copies on cancellation
     * @param transactions runs work in a transaction
     * @param outbox       keeps the events of a changed order in its transaction
     * @param relay        hands the events on once the order is stored
     * @param clock        the clock giving status change times
     */
    @Inject
    public OrderAdminService(OrderRepository orders, StockFacade stock, TransactionRunner transactions,
                             OrderEventOutbox outbox, OrderEventRelay relay, Clock clock) {
        this.orders = orders;
        this.stock = stock;
        this.transactions = transactions;
        this.outbox = outbox;
        this.relay = relay;
        this.clock = clock;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected OrderAdminService() {
        this(null, null, null, null, null, null);
    }

    /**
     * Returns one page of all orders, newest first.
     *
     * @param page which page to return
     * @return the page
     */
    @Override
    public Page<OrderSummary> orders(PageRequest page) {
        return orders.findAll(page).map(SalesMapper::summaryOf);
    }

    /**
     * Returns one page of the orders in one status, newest first.
     *
     * @param status the status
     * @param page   which page to return
     * @return the page
     */
    @Override
    public Page<OrderSummary> ordersIn(String status, PageRequest page) {
        return orders.findByStatus(SalesMapper.statusOf(status), page).map(SalesMapper::summaryOf);
    }

    /**
     * Returns any order.
     *
     * @param orderNumber the order number
     * @return the order
     */
    @Override
    public OrderDetails order(String orderNumber) {
        return SalesMapper.detailsOf(requireOrder(new OrderNumber(orderNumber)));
    }

    /**
     * Moves an order to another status. Cancelling puts the copies back into stock (ORD-7).
     *
     * @param orderNumber the order number
     * @param target      the new status
     * @return the updated order
     * @throws ConflictException if the change is not allowed from the current status (ORD-6)
     */
    @Override
    public OrderDetails changeStatus(String orderNumber, String target) {
        OrderStatus status = SalesMapper.statusOf(target);
        OrderNumber number = new OrderNumber(orderNumber);
        Order order = transactions.inTransaction(() -> {
            Order found = requireOrder(number);
            switch (status) {
                case PAID -> found.markPaid(clock);
                case SHIPPED -> found.ship(clock);
                case DELIVERED -> found.deliver(clock);
                case CANCELLED -> cancel(found);
                case CREATED -> found.status().requireCanMoveTo(OrderStatus.CREATED);
            }
            Order saved = orders.save(found);
            outbox.append(found.pullEvents());
            return saved;
        });
        relay.relayQuietly();
        return SalesMapper.detailsOf(order);
    }

    /**
     * Returns the settled sales of a period (ADM-12). The period's rules are the domain's
     * ({@link SalesPeriod}), so every caller meets them; the report only reads.
     *
     * @param from the first store day, or {@code null} for {@value SalesPeriod#DEFAULT_DAYS} days up to {@code to}
     * @param to   the last store day, or {@code null} for today in Istanbul
     * @return totals per day and the book rankings
     */
    @Override
    public SalesReport salesReport(LocalDate from, LocalDate to) {
        SalesPeriod period = SalesPeriod.of(from, to, clock);
        SalesReportData data = orders.salesReport(period);
        List<SalesReport.DailySales> daily = data.dailyIn(period).stream()
                .map(day -> new SalesReport.DailySales(day.date(), day.revenue(), day.orderCount(), day.unitsSold()))
                .toList();
        Money revenue = Money.sum(daily.stream().map(SalesReport.DailySales::revenue));
        long orderCount = daily.stream().mapToLong(SalesReport.DailySales::orderCount).sum();
        long unitsSold = daily.stream().mapToLong(SalesReport.DailySales::unitsSold).sum();
        return new SalesReport(period.from(), period.to(), revenue, orderCount, unitsSold, daily,
                data.bestSelling().stream().map(OrderAdminService::bookSalesOf).toList(),
                data.leastSelling().stream().map(OrderAdminService::bookSalesOf).toList());
    }

    private void cancel(Order order) {
        order.cancel(clock);
        stock.release(order.quantitiesByBook());
    }

    private static SalesReport.BookSales bookSalesOf(SalesReportData.BookSales sales) {
        return new SalesReport.BookSales(sales.bookId().value(), sales.title(), sales.unitsSold(), sales.revenue());
    }

    private Order requireOrder(OrderNumber number) {
        return orders.findByNumber(number).orElseThrow(() -> new NotFoundException("Order", number));
    }
}

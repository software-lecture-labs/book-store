package com.bookstore.sales.persistence;

import static com.bookstore.sales.persistence.SalesDb.snapshotOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.customer.domain.Customer;
import com.bookstore.sales.domain.Cart;
import com.bookstore.sales.domain.CartItem;
import com.bookstore.sales.domain.Order;
import com.bookstore.sales.domain.OrderEventOutbox;
import com.bookstore.sales.domain.OrderLine;
import com.bookstore.sales.domain.OrderNumber;
import com.bookstore.sales.domain.OrderPlaced;
import com.bookstore.sales.domain.OrderRequest;
import com.bookstore.sales.domain.OrderRequestLog;
import com.bookstore.sales.domain.OrderStatus;
import com.bookstore.sales.domain.OrderStatusChanged;
import com.bookstore.sales.domain.PaymentMethod;
import com.bookstore.sales.domain.ProductSnapshot;
import com.bookstore.sales.domain.SalesPeriod;
import com.bookstore.sales.domain.SalesReportData;
import com.bookstore.sales.domain.ShippingPolicy;
import com.bookstore.shared.jdbc.JdbcExecutor;
import com.bookstore.shared.kernel.error.ConflictException;
import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.money.Money;
import com.bookstore.shared.kernel.paging.PageRequest;
import com.bookstore.shared.kernel.testing.TestAddresses;
import com.bookstore.shared.kernel.testing.TestClock;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * The contract of the sales repositories and the order number sequence (ADR-0008): the in-memory,
 * H2 and PostgreSQL implementations must all pass these tests.
 */
abstract class SalesRepositoryContract {

    protected final SalesDb db = newDb();

    /** @return fresh, empty repositories of the implementation under test */
    protected abstract SalesDb newDb();

    @Nested
    class Carts {

        private final Customer customer = db.customers.customer("ayse@example.com");
        private final ProductSnapshot dune = snapshotOf(db.catalog.book("Dune", "100", 10));
        private final ProductSnapshot madonna = snapshotOf(db.catalog.book("Kürk Mantolu Madonna", "45.50", 3));

        @Test
        void customerWithoutACartHasNone() {
            assertThat(db.carts.findByCustomerId(customer.id())).isEmpty();
        }

        @Test
        void linesKeepTheirOrderQuantityAndPrice() {
            Cart cart = Cart.forCustomer(customer.id());
            cart.add(madonna, 2);
            cart.add(dune, 1);
            db.carts.save(cart);

            Cart loaded = db.carts.findByCustomerId(customer.id()).orElseThrow();

            assertThat(loaded.items()).containsExactly(new CartItem(madonna.bookId(), 2, Money.of("45.50")),
                    new CartItem(dune.bookId(), 1, Money.of("100.00")));
        }

        @Test
        void savingReplacesAllLines() {
            Cart cart = Cart.forCustomer(customer.id());
            cart.add(dune, 1);
            db.carts.save(cart);
            cart.clear();
            db.carts.save(cart);

            assertThat(db.carts.findByCustomerId(customer.id())).hasValueSatisfying(c -> assertThat(c.isEmpty()).isTrue());
        }

        @Test
        void guestCartsAreNotStored() {
            assertThatThrownBy(() -> db.carts.save(Cart.guest())).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Orders {

        private final Customer ayse = db.customers.customer("ayse@example.com");
        private final Customer mehmet = db.customers.customer("mehmet@example.com");
        private final ProductSnapshot dune = snapshotOf(db.catalog.book("Dune", "100", 10));
        private final ProductSnapshot madonna = snapshotOf(db.catalog.book("Kürk Mantolu Madonna", "45.50", 3));

        @Test
        void orderWithLinesAndAddressSurvivesTheRoundTrip() {
            Order placed = place(ayse, TestClock.CLOCK, Map.of(dune, 2, madonna, 1));

            Order loaded = db.orders.findByNumber(placed.number()).orElseThrow();

            assertThat(loaded.id()).isEqualTo(placed.id());
            assertThat(loaded.customerId()).isEqualTo(ayse.id());
            assertThat(loaded.lines()).containsExactlyInAnyOrderElementsOf(placed.lines());
            assertThat(loaded.lines()).extracting(OrderLine::bookTitle).containsExactlyElementsOf(
                    placed.lines().stream().map(OrderLine::bookTitle).toList());
            assertThat(loaded.shippingAddress()).isEqualTo(TestAddresses.home());
            assertThat(loaded.paymentMethod()).isEqualTo(PaymentMethod.BANK_TRANSFER);
            assertThat(loaded.total()).isEqualTo(placed.total());
            assertThat(loaded.status()).isEqualTo(OrderStatus.CREATED);
            assertThat(loaded.placedAt()).isEqualTo(TestClock.NOW);
        }

        @Test
        void statusChangesAreStored() {
            Order order = place(ayse, TestClock.CLOCK, Map.of(dune, 1));
            Clock later = Clock.offset(TestClock.CLOCK, Duration.ofDays(1));
            order.markPaid(later);
            db.orders.save(order);

            Order loaded = db.orders.findById(order.id()).orElseThrow();
            assertThat(loaded.status()).isEqualTo(OrderStatus.PAID);
            assertThat(loaded.statusChangedAt()).isEqualTo(later.instant());
            assertThat(loaded.version()).isEqualTo(1);
        }

        @Test
        void twoAdministratorsCannotBothChangeTheSameOrder() {
            Order order = place(ayse, TestClock.CLOCK, Map.of(dune, 1));
            Order first = db.orders.findById(order.id()).orElseThrow();
            Order second = db.orders.findById(order.id()).orElseThrow();

            first.markPaid(TestClock.CLOCK);
            db.orders.save(first);
            second.cancel(TestClock.CLOCK);

            assertThatThrownBy(() -> db.orders.save(second))
                    .isInstanceOfSatisfying(ConflictException.class,
                            e -> assertThat(e.code()).isEqualTo(JdbcExecutor.CONCURRENT_MODIFICATION));
        }

        @Test
        void listsAreNewestFirstAndFiltered() {
            Order old = place(ayse, TestClock.CLOCK, Map.of(dune, 1));
            Order recent = place(ayse, Clock.offset(TestClock.CLOCK, Duration.ofHours(2)), Map.of(dune, 1));
            Order other = place(mehmet, Clock.offset(TestClock.CLOCK, Duration.ofHours(1)), Map.of(madonna, 1));
            other.markPaid(TestClock.CLOCK);
            db.orders.save(other);

            assertThat(db.orders.findByCustomerId(ayse.id(), PageRequest.first()).content())
                    .extracting(Order::number).containsExactly(recent.number(), old.number());
            assertThat(db.orders.findAll(PageRequest.first()).content())
                    .extracting(Order::number).containsExactly(recent.number(), other.number(), old.number());
            assertThat(db.orders.findByStatus(OrderStatus.PAID, PageRequest.first()).content())
                    .extracting(Order::number).containsExactly(other.number());
            assertThat(db.orders.findByStatus(OrderStatus.DELIVERED, PageRequest.first()).isEmpty()).isTrue();
        }

        @Test
        void knowsWhoReceivedWhichBook() {
            Order order = place(ayse, TestClock.CLOCK, Map.of(dune, 1));
            assertThat(db.orders.hasDeliveredBook(ayse.id(), dune.bookId())).isFalse();

            order.markPaid(TestClock.CLOCK);
            order.ship(TestClock.CLOCK);
            order.deliver(TestClock.CLOCK);
            db.orders.save(order);

            assertThat(db.orders.hasDeliveredBook(ayse.id(), dune.bookId())).isTrue();
            assertThat(db.orders.hasDeliveredBook(ayse.id(), madonna.bookId())).isFalse();
            assertThat(db.orders.hasDeliveredBook(mehmet.id(), dune.bookId())).isFalse();
        }

        @Test
        void salesReportCountsOnlySettledOrdersOfTheStoreDaysInIstanbul() {
            Order paid = paid(place(ayse, TestClock.CLOCK, Map.of(dune, 2)));
            Order delivered = place(mehmet, Clock.offset(TestClock.CLOCK, Duration.ofHours(1)), Map.of(madonna, 1));
            delivered.markPaid(TestClock.CLOCK);
            delivered.ship(TestClock.CLOCK);
            delivered.deliver(TestClock.CLOCK);
            db.orders.save(delivered);
            Order cancelled = place(ayse, TestClock.CLOCK, Map.of(dune, 7));
            cancelled.cancel(TestClock.CLOCK);
            db.orders.save(cancelled);
            place(mehmet, TestClock.CLOCK, Map.of(madonna, 2));
            // 00:30 in Istanbul on 14 November, still 13 November in UTC.
            Order afterMidnight = paid(place(ayse, at("2026-11-13T21:30:00Z"), Map.of(dune, 1)));
            // 23:59:59 in Istanbul on 13 November.
            Order beforeMidnight = paid(place(mehmet, at("2026-11-13T20:59:59Z"), Map.of(madonna, 1)));
            // 23:59 in Istanbul on 12 November, the day before the period.
            paid(place(ayse, at("2026-11-12T20:59:00Z"), Map.of(dune, 4)));
            // 00:00 in Istanbul on 15 November, the day after the period.
            paid(place(ayse, at("2026-11-14T21:00:00Z"), Map.of(dune, 4)));
            SalesPeriod period = new SalesPeriod(LocalDate.parse("2026-11-13"), LocalDate.parse("2026-11-14"));

            SalesReportData report = db.orders.salesReport(period);

            assertThat(report.dailyIn(period)).containsExactly(
                    new SalesReportData.DailySales(LocalDate.parse("2026-11-13"), beforeMidnight.total(), 1, 1),
                    new SalesReportData.DailySales(LocalDate.parse("2026-11-14"),
                            paid.total().plus(delivered.total()).plus(afterMidnight.total()), 3, 4));
            assertThat(report.bestSelling()).extracting(SalesReportData.BookSales::bookId)
                    .containsExactly(dune.bookId(), madonna.bookId());
            assertThat(report.bestSelling()).extracting(SalesReportData.BookSales::unitsSold)
                    .containsExactly(3L, 2L);
            assertThat(report.bestSelling().get(0).revenue()).isEqualTo(Money.of("300"));
            assertThat(report.leastSelling()).extracting(SalesReportData.BookSales::bookId)
                    .containsExactly(madonna.bookId(), dune.bookId());
        }

        @Test
        void salesRankingsHoldFiveBooksAndBreakTiesByRevenue() {
            List<ProductSnapshot> books = new ArrayList<>();
            for (int i = 1; i <= 6; i++) {
                books.add(snapshotOf(db.catalog.book("Book " + i, String.valueOf(10 * i), 50)));
            }
            // Book 1 and Book 2 both sell two copies; Book 2 earns more. Book 6 sells most.
            Map<Integer, Integer> copies = Map.of(0, 2, 1, 2, 2, 3, 3, 4, 4, 5, 5, 9);
            copies.forEach((index, quantity) -> paid(place(ayse, TestClock.CLOCK, Map.of(books.get(index), quantity))));
            SalesPeriod period = new SalesPeriod(LocalDate.parse("2026-11-14"), LocalDate.parse("2026-11-14"));

            SalesReportData report = db.orders.salesReport(period);

            assertThat(report.bestSelling()).extracting(SalesReportData.BookSales::title)
                    .containsExactly("Book 6", "Book 5", "Book 4", "Book 3", "Book 2");
            assertThat(report.leastSelling()).extracting(SalesReportData.BookSales::title)
                    .containsExactly("Book 1", "Book 2", "Book 3", "Book 4", "Book 5");
            assertThat(report.hourly()).singleElement().satisfies(hour -> {
                assertThat(hour.hour()).isEqualTo(Instant.parse("2026-11-14T10:00:00Z"));
                assertThat(hour.orderCount()).isEqualTo(6);
                assertThat(hour.unitsSold()).isEqualTo(25);
            });
        }

        @Test
        void aPeriodWithoutSalesIsEmpty() {
            paid(place(ayse, TestClock.CLOCK, Map.of(dune, 1)));
            SalesPeriod period = new SalesPeriod(LocalDate.parse("2026-10-01"), LocalDate.parse("2026-10-31"));

            SalesReportData report = db.orders.salesReport(period);

            assertThat(report.hourly()).isEmpty();
            assertThat(report.bestSelling()).isEmpty();
            assertThat(report.leastSelling()).isEmpty();
            assertThat(report.dailyIn(period)).hasSize(31)
                    .allSatisfy(day -> assertThat(day.revenue()).isEqualTo(Money.ZERO));
        }

        private Order paid(Order order) {
            order.markPaid(TestClock.CLOCK);
            return db.orders.save(order);
        }

        private Clock at(String instant) {
            return Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
        }

        private Order place(Customer customer, Clock clock, Map<ProductSnapshot, Integer> lines) {
            Cart cart = Cart.forCustomer(customer.id());
            lines.forEach(cart::add);
            Map<BookId, ProductSnapshot> products = new LinkedHashMap<>();
            lines.keySet().forEach(product -> products.put(product.bookId(), product));
            Order order = Order.place(db.orderNumbers.next(Year.of(2026)), customer.id(), cart, products,
                    TestAddresses.home(), PaymentMethod.BANK_TRANSFER, ShippingPolicy.standard(), clock);
            return db.orders.save(order);
        }
    }

    @Nested
    class OrderRequests {

        private final CustomerId ayse = CustomerId.of(10);
        private final OrderRequest first = new OrderRequest(ayse, "key-1", "1:CREDIT_CARD",
                new OrderNumber("BS-2026-000001"), TestClock.CLOCK.instant());

        @Test
        void aRecordedKeyIsFoundForItsCustomerOnly() {
            db.requests.record(first);

            assertThat(db.requests.find(ayse, "key-1")).contains(first);
            assertThat(db.requests.find(ayse, "key-2")).isEmpty();
            assertThat(db.requests.find(CustomerId.of(11), "key-1")).isEmpty();
        }

        @Test
        void aKeyIsRecordedOncePerCustomer() {
            db.requests.record(first);
            db.requests.record(new OrderRequest(CustomerId.of(11), "key-1", "2:BANK_TRANSFER",
                    new OrderNumber("BS-2026-000002"), TestClock.CLOCK.instant()));

            assertThatThrownBy(() -> db.requests.record(new OrderRequest(ayse, "key-1", "1:CREDIT_CARD",
                    new OrderNumber("BS-2026-000003"), TestClock.CLOCK.instant())))
                    .isInstanceOfSatisfying(ConflictException.class,
                            e -> assertThat(e.code()).isEqualTo(OrderRequestLog.DUPLICATE_KEY));
        }
    }

    @Nested
    class Outbox {

        private final Instant at = TestClock.CLOCK.instant();
        private final OrderPlaced placed = new OrderPlaced(new OrderNumber("BS-2026-000001"), CustomerId.of(10),
                Money.of("144.90"), at);
        private final OrderStatusChanged shipped = new OrderStatusChanged(new OrderNumber("BS-2026-000001"),
                CustomerId.of(10), OrderStatus.PAID, OrderStatus.SHIPPED, at.plusSeconds(60));

        @Test
        void eventsComeBackWholeOldestFirstUntilPublished() {
            db.outbox.append(List.of(placed, shipped));

            List<OrderEventOutbox.Pending> pending = db.outbox.pending(10);
            assertThat(pending).extracting(OrderEventOutbox.Pending::event).containsExactly(placed, shipped);
            assertThat(db.outbox.pending(1)).hasSize(1);

            db.outbox.markPublished(pending.getFirst().id(), at);
            assertThat(db.outbox.pending(10)).extracting(OrderEventOutbox.Pending::event).containsExactly(shipped);
        }

        @Test
        void anEventWithoutACustomerIsKeptToo() {
            OrderPlaced anonymous = new OrderPlaced(new OrderNumber("BS-2026-000002"), null, Money.of("10.00"), at);
            db.outbox.append(List.of(anonymous));

            assertThat(db.outbox.pending(10)).extracting(OrderEventOutbox.Pending::event).containsExactly(anonymous);
        }
    }

    @Nested
    class OrderNumbers {

        @Test
        void countPerYear() {
            assertThat(db.orderNumbers.next(Year.of(2026)).value()).isEqualTo("BS-2026-000001");
            assertThat(db.orderNumbers.next(Year.of(2026)).value()).isEqualTo("BS-2026-000002");
            assertThat(db.orderNumbers.next(Year.of(2027)).value()).isEqualTo("BS-2027-000001");
        }

        @Test
        void neverHandOutTheSameNumberTwiceUnderConcurrency() throws Exception {
            Set<OrderNumber> numbers = ConcurrentHashMap.newKeySet();
            try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
                List<Future<?>> tasks = new ArrayList<>();
                for (int i = 0; i < 200; i++) {
                    tasks.add(pool.submit(() -> numbers.add(db.orderNumbers.next(Year.of(2026)))));
                }
                for (Future<?> task : tasks) {
                    task.get();
                }
            }

            assertThat(numbers).hasSize(200);
            assertThat(numbers).extracting(OrderNumber::sequence).contains(1L, 200L);
        }
    }
}

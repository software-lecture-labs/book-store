package com.bookstore.sales.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.sales.api.OrderDetails;
import com.bookstore.sales.api.OrderSummary;
import com.bookstore.sales.domain.Order;
import com.bookstore.sales.domain.OrderEvent;
import com.bookstore.sales.domain.OrderPlaced;
import com.bookstore.sales.domain.OrderStatus;
import com.bookstore.sales.domain.OrderStatusChanged;
import com.bookstore.sales.domain.Shipment;
import com.bookstore.shared.kernel.error.AccessDeniedException;
import com.bookstore.shared.kernel.error.ConflictException;
import com.bookstore.shared.kernel.error.NotFoundException;
import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.error.ValidationException;
import com.bookstore.shared.kernel.event.DomainEvent;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.paging.Page;
import com.bookstore.shared.kernel.paging.PageRequest;

import org.junit.jupiter.api.Test;

/** The customer's order history and the administrator's order management. */
class OrderManagementTest {

    private final SalesShop shop = new SalesShop();
    private final FakeCatalog.Item dune = shop.book("Dune", "100.00", 10);
    private final CustomerId ayse = shop.customer("ayse@example.com");
    private final CustomerId mehmet = shop.customer("mehmet@example.com");

    @Test
    void customersSeeOnlyTheirOwnOrders() {
        String aysesOrder = shop.buy(ayse, dune, 1).orderNumber();
        shop.buy(mehmet, dune, 2);
        shop.buy(ayse, dune, 3);

        Page<OrderSummary> page = shop.myOrders.myOrders(ayse, PageRequest.first());

        assertThat(page.content()).extracting(OrderSummary::customerId).containsOnly(ayse);
        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(shop.myOrders.myOrder(ayse, aysesOrder).lines())
                .singleElement()
                .satisfies(line -> assertThat(line.quantity()).isEqualTo(1));
        assertThatThrownBy(() -> shop.myOrders.myOrder(mehmet, aysesOrder)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> shop.myOrders.myOrder(ayse, "BS-2026-999999")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void administratorMovesAnOrderToDeliveredAndTheCustomerIsToldEachTime() {
        String number = shop.buy(ayse, dune, 1).orderNumber();
        shop.notifier.clear();

        shop.orderAdmin.ship(number, "Aras Kargo", "AR-1");
        OrderDetails delivered = shop.orderAdmin.changeStatus(number, "DELIVERED");

        assertThat(delivered.status()).isEqualTo("DELIVERED");
        assertThat(delivered.nextStatuses()).isEmpty();
        assertThat(shop.notifier.events()).extracting(OrderManagementTest::newStatus)
                .containsExactly(OrderStatus.SHIPPED, OrderStatus.DELIVERED);
    }

    @Test
    void cancellingReturnsTheStock() {
        String number = shop.buy(ayse, dune, 4).orderNumber();
        assertThat(shop.catalog.stockOf(dune.id())).isEqualTo(6);

        shop.orderAdmin.changeStatus(number, "CANCELLED");

        assertThat(shop.catalog.stockOf(dune.id())).isEqualTo(10);
        assertThat(shop.orderAdmin.order(number).status()).isEqualTo("CANCELLED");
    }

    @Test
    void shippedOrderCannotBeCancelled() {
        String number = shop.buy(ayse, dune, 4).orderNumber();
        shop.orderAdmin.ship(number, "Aras Kargo", "AR-1");

        assertThatThrownBy(() -> shop.orderAdmin.changeStatus(number, "CANCELLED"))
                .isInstanceOfSatisfying(ConflictException.class,
                        e -> assertThat(e.code()).isEqualTo(OrderStatus.ILLEGAL_TRANSITION));
        assertThat(shop.catalog.stockOf(dune.id())).isEqualTo(6);
        assertThatThrownBy(() -> shop.orderAdmin.changeStatus(number, "CREATED"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void administratorShipsWithATrackingNumberTheCustomerSees() {
        String number = shop.buy(ayse, dune, 1).orderNumber();
        shop.notifier.clear();

        OrderDetails shipped = shop.orderAdmin.ship(number, "  Yurtiçi Kargo ", "YK-123456");

        assertThat(shipped.status()).isEqualTo("SHIPPED");
        assertThat(shipped.carrier()).isEqualTo("Yurtiçi Kargo");
        OrderDetails seen = shop.myOrders.myOrder(ayse, number);
        assertThat(seen.carrier()).isEqualTo("Yurtiçi Kargo");
        assertThat(seen.trackingNumber()).isEqualTo("YK-123456");
        assertThat(shop.notifier.events()).extracting(OrderManagementTest::newStatus)
                .containsExactly(OrderStatus.SHIPPED);
        // The notification itself carries the courier and tracking number.
        assertThat(shop.notifier.events()).singleElement()
                .isInstanceOfSatisfying(OrderStatusChanged.class,
                        changed -> assertThat(changed.shipment()).isEqualTo(new Shipment("Yurtiçi Kargo", "YK-123456")));
    }

    @Test
    void theStatusEndpointCannotShipWithoutATrackingNumber() {
        String number = shop.buy(ayse, dune, 1).orderNumber();

        assertThatThrownBy(() -> shop.orderAdmin.changeStatus(number, "SHIPPED"))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        e -> assertThat(e.code()).isEqualTo(Order.SHIPMENT_REQUIRED));
        assertThat(shop.orderAdmin.order(number).status()).isEqualTo("PAID");
    }

    @Test
    void shippingNeedsAValidTrackingNumberAndAPaidOrder() {
        String number = shop.buy(ayse, dune, 1).orderNumber();

        assertThatThrownBy(() -> shop.orderAdmin.ship(number, "Yurtiçi Kargo", "YK 12/34"))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> shop.orderAdmin.ship(number, " ", "YK-1")).isInstanceOf(ValidationException.class);
        assertThat(shop.orderAdmin.order(number).status()).isEqualTo("PAID");
        assertThat(shop.orderAdmin.order(number).trackingNumber()).isNull();

        shop.orderAdmin.ship(number, "Aras Kargo", "AR-1");

        assertThatThrownBy(() -> shop.orderAdmin.ship(number, "Aras Kargo", "AR-2"))
                .isInstanceOfSatisfying(ConflictException.class,
                        e -> assertThat(e.code()).isEqualTo(OrderStatus.ILLEGAL_TRANSITION));
        assertThatThrownBy(() -> shop.orderAdmin.ship("BS-2026-999999", "Aras Kargo", "AR-3"))
                .isInstanceOf(NotFoundException.class);
        assertThat(shop.orderAdmin.order(number).trackingNumber()).isEqualTo("AR-1");
    }

    @Test
    void administratorFiltersOrdersByStatus() {
        String shipped = shop.buy(ayse, dune, 1).orderNumber();
        shop.buy(mehmet, dune, 1);
        shop.orderAdmin.ship(shipped, "Aras Kargo", "AR-1");

        assertThat(shop.orderAdmin.ordersIn("SHIPPED", PageRequest.first()).content())
                .extracting(OrderSummary::orderNumber).containsExactly(shipped);
        assertThat(shop.orderAdmin.orders(PageRequest.first()).totalElements()).isEqualTo(2);
    }

    private static OrderStatus newStatus(DomainEvent event) {
        return switch ((OrderEvent) event) {
            case OrderStatusChanged changed -> changed.to();
            case OrderPlaced placed -> OrderStatus.CREATED;
        };
    }
}

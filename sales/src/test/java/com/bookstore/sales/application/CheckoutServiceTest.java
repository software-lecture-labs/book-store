package com.bookstore.sales.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.sales.api.CartChangedException;
import com.bookstore.sales.api.CartNotice;
import com.bookstore.sales.api.CartRef;
import com.bookstore.sales.api.CheckoutQuote;
import com.bookstore.sales.api.OrderDetails;
import com.bookstore.sales.api.PaymentDeclinedException;
import com.bookstore.sales.api.PlaceOrderCommand;
import com.bookstore.sales.domain.Coupon;
import com.bookstore.sales.domain.Order;
import com.bookstore.sales.domain.OrderPlaced;
import com.bookstore.sales.domain.OrderRequest;
import com.bookstore.sales.domain.OrderRequestLog;
import com.bookstore.sales.domain.OrderStatus;
import com.bookstore.sales.domain.OrderStatusChanged;
import com.bookstore.shared.kernel.error.NotFoundException;
import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.error.TooManyAttemptsException;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.money.Money;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;

class CheckoutServiceTest {

    private final SalesShop shop = new SalesShop();
    private final FakeCatalog.Item dune = shop.book("Dune", "100.00", 10);
    private final FakeCatalog.Item madonna = shop.book("Kürk Mantolu Madonna", "45.50", 3);
    private final CustomerId customerId = shop.customer("ayse@example.com");
    private final CartRef cart = CartRef.customer(customerId);

    @Test
    void cardPaymentPlacesAPaidOrderAndEmptiesTheCart() {
        shop.cart.add(cart, dune.id(), 2);
        shop.cart.add(cart, madonna.id(), 1);

        OrderDetails order = place("CREDIT_CARD");

        assertThat(order.orderNumber()).isEqualTo("BS-2026-000001");
        assertThat(order.status()).isEqualTo("PAID");
        assertThat(order.total()).isEqualTo(Money.of("295.40"));
        assertThat(order.shippingAddress()).isEqualTo(SalesShop.address());
        assertThat(shop.payments.charged()).containsExactly(Money.of("295.40"));
        assertThat(shop.cart.view(cart).isEmpty()).isTrue();
        assertThat(shop.catalog.stockOf(dune.id())).isEqualTo(8);
        assertThat(shop.orders.count()).isEqualTo(1);
    }

    @Test
    void customerIsNotifiedOnlyAfterTheOrderIsStored() {
        shop.cart.add(cart, dune.id(), 1);

        place("CREDIT_CARD");

        assertThat(shop.notifier.events()).hasSize(2);
        assertThat(shop.notifier.events().get(0)).isInstanceOf(OrderPlaced.class);
        assertThat(shop.notifier.events().get(1)).isInstanceOfSatisfying(OrderStatusChanged.class,
                e -> assertThat(e.to()).isEqualTo(OrderStatus.PAID));
    }

    @Test
    void bankTransferWaitsForPayment() {
        shop.cart.add(cart, dune.id(), 1);

        OrderDetails order = place("BANK_TRANSFER");

        assertThat(order.status()).isEqualTo("CREATED");
        assertThat(order.nextStatuses()).containsExactlyInAnyOrder("PAID", "CANCELLED");
        assertThat(shop.payments.charged()).isEmpty();
        assertThat(shop.notifier.events()).singleElement().isInstanceOf(OrderPlaced.class);
    }

    @Test
    void declinedCardPlacesNoOrderAndKeepsTheCart() {
        shop.cart.add(cart, dune.id(), 1);
        shop.payments.declineNext("Insufficient funds");

        assertThatThrownBy(() -> place("CREDIT_CARD"))
                .isInstanceOfSatisfying(PaymentDeclinedException.class,
                        e -> assertThat(e.reason()).isEqualTo("Insufficient funds"));

        assertThat(shop.orders.count()).isZero();
        assertThat(shop.cart.itemCount(cart)).isEqualTo(1);
        assertThat(shop.notifier.events()).isEmpty();
    }

    @Test
    void priceChangeStopsCheckoutUntilTheCustomerHasSeenIt() {
        shop.cart.add(cart, dune.id(), 1);
        dune.changePrice(Money.of("120.00"));

        assertThatThrownBy(() -> place("CREDIT_CARD"))
                .isInstanceOfSatisfying(CartChangedException.class, e -> assertThat(e.adjustments())
                        .containsExactly(new CartNotice.PriceChanged(dune.id(), "Dune", Money.of("100.00"),
                                Money.of("120.00"))));
        assertThat(shop.orders.count()).isZero();

        OrderDetails order = place("CREDIT_CARD");
        assertThat(order.subtotal()).isEqualTo(Money.of("120.00"));
    }

    @Test
    void bookSoldOutSinceItWasAddedStopsCheckout() {
        shop.cart.add(cart, madonna.id(), 3);
        madonna.changeStock(0);

        assertThatThrownBy(() -> place("CREDIT_CARD")).isInstanceOf(CartChangedException.class);
        assertThat(shop.cart.view(cart).isEmpty()).isTrue();
    }

    @Test
    void emptyCartCannotBeOrdered() {
        assertThatThrownBy(() -> place("CREDIT_CARD"))
                .isInstanceOfSatisfying(RuleViolationException.class, e -> assertThat(e.code()).isEqualTo(Order.EMPTY_CART));
    }

    @Test
    void addressMustBelongToTheCustomer() {
        CustomerId other = shop.customer("mehmet@example.com");
        shop.cart.add(cart, dune.id(), 1);

        assertThatThrownBy(() -> shop.checkout.placeOrder(
                new PlaceOrderCommand(customerId, shop.defaultAddressId(other), "CREDIT_CARD")))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void orderNumbersAreSequential() {
        shop.cart.add(cart, dune.id(), 1);
        String first = place("CREDIT_CARD").orderNumber();
        shop.cart.add(cart, dune.id(), 1);
        String second = place("CREDIT_CARD").orderNumber();

        assertThat(first).isEqualTo("BS-2026-000001");
        assertThat(second).isEqualTo("BS-2026-000002");
    }

    @Test
    void laterPriceChangesDoNotAlterThePlacedOrder() {
        shop.cart.add(cart, dune.id(), 1);
        String number = place("CREDIT_CARD").orderNumber();

        dune.changePrice(Money.of("500.00"));

        assertThat(shop.myOrders.myOrder(customerId, number).lines().getFirst().unitPrice())
                .isEqualTo(Money.of("100.00"));
    }

    @Test
    void aRepeatedRequestGetsTheFirstOrderAndIsChargedOnce() {
        shop.cart.add(cart, dune.id(), 1);
        long address = shop.defaultAddressId(customerId);

        OrderDetails first = shop.checkout.placeOrder(new PlaceOrderCommand(customerId, address, "CREDIT_CARD", "k-1"));
        OrderDetails repeat = shop.checkout.placeOrder(new PlaceOrderCommand(customerId, address, "CREDIT_CARD", "k-1"));

        assertThat(repeat).isEqualTo(first);
        assertThat(shop.orders.count()).isEqualTo(1);
        assertThat(shop.payments.charged()).hasSize(1);
        assertThat(shop.catalog.stockOf(dune.id())).isEqualTo(9);
    }

    @Test
    void aRepeatThatMissedTheFirstRequestStillGetsItsOrder() {
        shop.cart.add(cart, dune.id(), 1);
        long address = shop.defaultAddressId(customerId);
        OrderDetails first = shop.checkout.placeOrder(new PlaceOrderCommand(customerId, address, "CREDIT_CARD", "k-1"));
        // The repeat looked for the key before the first request committed, so it did not see it then;
        // by the time it reaches the cart, the first request has emptied it.
        AtomicBoolean notYet = new AtomicBoolean(true);
        OrderRequestLog lateLog = new OrderRequestLog() {
            @Override
            public Optional<OrderRequest> find(CustomerId customer, String key) {
                return notYet.getAndSet(false) ? Optional.empty() : shop.requests.find(customer, key);
            }

            @Override
            public void record(OrderRequest request) {
                shop.requests.record(request);
            }
        };
        CheckoutService repeat = new CheckoutService(shop.customers, shop.carts, shop.catalog, shop.orders,
                shop.orderNumbers, lateLog, shop.payments, shop.shipping, shop.couponRepository, shop.redemption, shop.transactions,
                shop.outbox, shop.relay,
                SalesShop.CLOCK);

        OrderDetails answer = repeat.placeOrder(new PlaceOrderCommand(customerId, address, "CREDIT_CARD", "k-1"));

        assertThat(answer).isEqualTo(first);
        assertThat(shop.orders.count()).isEqualTo(1);
    }

    @Test
    void aKeyCannotBeReusedForAnotherRequest() {
        shop.cart.add(cart, dune.id(), 1);
        long address = shop.defaultAddressId(customerId);
        shop.checkout.placeOrder(new PlaceOrderCommand(customerId, address, "CREDIT_CARD", "k-1"));

        assertThatThrownBy(() -> shop.checkout.placeOrder(new PlaceOrderCommand(customerId, address, "BANK_TRANSFER",
                "k-1")))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        e -> assertThat(e.code()).isEqualTo(CheckoutService.KEY_REUSED));
        assertThat(shop.orders.count()).isEqualTo(1);
    }

    @Test
    void ordersWithoutAKeyOrWithNewKeysAreSeparateOrders() {
        long address = shop.defaultAddressId(customerId);
        shop.cart.add(cart, dune.id(), 1);
        shop.checkout.placeOrder(new PlaceOrderCommand(customerId, address, "CREDIT_CARD"));
        shop.cart.add(cart, dune.id(), 1);
        shop.checkout.placeOrder(new PlaceOrderCommand(customerId, address, "CREDIT_CARD", "k-2"));

        assertThat(shop.orders.count()).isEqualTo(2);
        assertThat(shop.requests.size()).isEqualTo(1);
    }

    @Test
    void aCouponTakesItsPercentageOffTheBooksButNotTheShipping() {
        shop.coupons.create("kitap10", 10, LocalDate.of(2026, 12, 31));
        shop.cart.add(cart, dune.id(), 2);
        shop.cart.add(cart, madonna.id(), 1);

        OrderDetails order = shop.checkout.placeOrder(new PlaceOrderCommand(customerId, shop.defaultAddressId(customerId),
                "CREDIT_CARD", null, " Kitap10 "));

        assertThat(order.couponCode()).isEqualTo("KITAP10");
        assertThat(order.subtotal()).isEqualTo(Money.of("245.50"));
        assertThat(order.discount()).isEqualTo(Money.of("24.55"));
        assertThat(order.shippingCost()).isEqualTo(Money.of("49.90"));
        assertThat(order.total()).isEqualTo(Money.of("270.85"));
        assertThat(shop.payments.charged()).containsExactly(Money.of("270.85"));
    }

    @Test
    void theQuoteHasTheSameAmountsAsTheOrder() {
        shop.coupons.create("kitap10", 10, LocalDate.of(2026, 12, 31));
        shop.cart.add(cart, dune.id(), 2);
        shop.cart.add(cart, madonna.id(), 1);

        CheckoutQuote quote = shop.checkout.quote(customerId, " Kitap10 ");
        OrderDetails order = shop.checkout.placeOrder(new PlaceOrderCommand(customerId, shop.defaultAddressId(customerId),
                "CREDIT_CARD", null, "KITAP10"));

        assertThat(quote).isEqualTo(new CheckoutQuote("KITAP10", 10, Money.of("245.50"), Money.of("24.55"),
                Money.of("49.90"), Money.of("270.85")));
        assertThat(List.of(order.subtotal(), order.discount(), order.shippingCost(), order.total()))
                .containsExactly(quote.subtotal(), quote.discount(), quote.shippingCost(), quote.total());
    }

    @Test
    void withoutACouponTheQuoteIsTheCartsTotal() {
        shop.cart.add(cart, dune.id(), 1);

        CheckoutQuote quote = shop.checkout.quote(customerId, " ");

        assertThat(quote.couponCode()).isNull();
        assertThat(quote.discount()).isEqualTo(Money.ZERO);
        assertThat(quote.total()).isEqualTo(shop.cart.view(cart).total());
        assertThatThrownBy(() -> shop.checkout.quote(CustomerId.of(999), null))
                .isInstanceOfSatisfying(RuleViolationException.class, e -> assertThat(e.code()).isEqualTo(Order.EMPTY_CART));
    }

    @Test
    void aWrongCodeAtCheckoutCountsTowardsTheGuessingLimit() {
        shop.cart.add(cart, dune.id(), 1);
        long address = shop.defaultAddressId(customerId);
        for (int i = 0; i < CouponRedemption.MAX_ATTEMPTS; i++) {
            String guess = "TAHMIN" + i;
            assertThatThrownBy(() -> shop.checkout.placeOrder(
                    new PlaceOrderCommand(customerId, address, "CREDIT_CARD", null, guess)))
                    .isInstanceOf(RuleViolationException.class);
        }

        assertThatThrownBy(() -> shop.checkout.quote(customerId, "TAHMIN99"))
                .isInstanceOf(TooManyAttemptsException.class);
        assertThat(shop.orders.count()).isZero();
    }

    @Test
    void anUnknownExpiredOrSwitchedOffCouponPlacesNoOrder() {
        shop.coupons.create("SON-GUN", 10, LocalDate.of(2026, 11, 14));
        shop.coupons.create("KAPALI", 10, LocalDate.of(2026, 12, 31));
        shop.coupons.setActive("KAPALI", false);
        shop.cart.add(cart, dune.id(), 1);
        long address = shop.defaultAddressId(customerId);

        for (String code : new String[] {"YOK", "x", "KAPALI"}) {
            assertThatThrownBy(() -> shop.checkout.placeOrder(
                    new PlaceOrderCommand(customerId, address, "CREDIT_CARD", null, code)))
                    .isInstanceOfSatisfying(RuleViolationException.class,
                            e -> assertThat(e.code()).isEqualTo(Coupon.INVALID));
        }
        assertThat(shop.orders.count()).isZero();
        assertThat(shop.cart.view(cart).isEmpty()).isFalse();

        OrderDetails lastDay = shop.checkout.placeOrder(new PlaceOrderCommand(customerId, address, "CREDIT_CARD",
                null, "SON-GUN"));
        assertThat(lastDay.discount()).isEqualTo(Money.of("10.00"));
    }

    @Test
    void theSameKeyWithAnotherCouponIsAnotherRequest() {
        shop.coupons.create("KITAP10", 10, LocalDate.of(2026, 12, 31));
        shop.cart.add(cart, dune.id(), 1);
        long address = shop.defaultAddressId(customerId);
        shop.checkout.placeOrder(new PlaceOrderCommand(customerId, address, "CREDIT_CARD", "k-9", "KITAP10"));

        assertThat(shop.checkout.placeOrder(new PlaceOrderCommand(customerId, address, "CREDIT_CARD", "k-9", "kitap10"))
                .couponCode()).isEqualTo("KITAP10");
        assertThatThrownBy(() -> shop.checkout.placeOrder(new PlaceOrderCommand(customerId, address, "CREDIT_CARD", "k-9")))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        e -> assertThat(e.code()).isEqualTo(CheckoutService.KEY_REUSED));
    }

    private OrderDetails place(String method) {
        return shop.checkout.placeOrder(new PlaceOrderCommand(customerId, shop.defaultAddressId(customerId), method));
    }
}

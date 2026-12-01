package com.bookstore.sales.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.sales.api.OrderDetails;
import com.bookstore.sales.api.SalesReport;
import com.bookstore.sales.domain.SalesPeriod;
import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.money.Money;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/** The administrator's sales report (ADM-12) through the use case, as every caller reaches it. */
class SalesReportTest {

    private static final LocalDate TODAY = LocalDate.parse("2026-11-14");

    private final SalesShop shop = new SalesShop();
    private final FakeCatalog.Item dune = shop.book("Dune", "100.00", 20);
    private final FakeCatalog.Item madonna = shop.book("Kürk Mantolu Madonna", "45.50", 20);
    private final CustomerId ayse = shop.customer("ayse@example.com");
    private final CustomerId mehmet = shop.customer("mehmet@example.com");

    @Test
    void theLastThirtyStoreDaysAreShownByDefault() {
        SalesReport report = shop.orderAdmin.salesReport(null, null);

        assertThat(report.to()).isEqualTo(TODAY);
        assertThat(report.from()).isEqualTo(TODAY.minusDays(29));
        assertThat(report.daily()).hasSize(30).extracting(SalesReport.DailySales::date).endsWith(TODAY);
        assertThat(report.revenue()).isEqualTo(Money.ZERO);
        assertThat(report.bestSelling()).isEmpty();
    }

    @Test
    void cancelledOrdersNeverCount() {
        OrderDetails kept = shop.buy(ayse, dune, 2);
        OrderDetails received = shop.buyAndReceive(mehmet, madonna);
        OrderDetails cancelled = shop.buy(mehmet, dune, 5);
        shop.orderAdmin.changeStatus(cancelled.orderNumber(), "CANCELLED");

        SalesReport report = shop.orderAdmin.salesReport(TODAY, TODAY);

        assertThat(report.orderCount()).isEqualTo(2);
        assertThat(report.unitsSold()).isEqualTo(3);
        assertThat(report.revenue()).isEqualTo(kept.total().plus(received.total()));
        assertThat(report.daily()).singleElement().satisfies(day -> {
            assertThat(day.orderCount()).isEqualTo(2);
            assertThat(day.unitsSold()).isEqualTo(3);
        });
        assertThat(report.bestSelling()).extracting(SalesReport.BookSales::title)
                .containsExactly("Dune", "Kürk Mantolu Madonna");
        assertThat(report.bestSelling().get(0).unitsSold()).isEqualTo(2);
        assertThat(report.leastSelling()).extracting(SalesReport.BookSales::title)
                .containsExactly("Kürk Mantolu Madonna", "Dune");
    }

    @Test
    void thePeriodRulesHoldForEveryCaller() {
        assertThatThrownBy(() -> shop.orderAdmin.salesReport(TODAY, TODAY.minusDays(1)))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        e -> assertThat(e.code()).isEqualTo(SalesPeriod.REVERSED));
        assertThatThrownBy(() -> shop.orderAdmin.salesReport(TODAY.minusDays(SalesPeriod.MAX_DAYS), TODAY))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        e -> assertThat(e.code()).isEqualTo(SalesPeriod.TOO_LONG));
        assertThat(shop.orderAdmin.salesReport(TODAY.minusDays(SalesPeriod.MAX_DAYS - 1L), TODAY).daily())
                .hasSize(SalesPeriod.MAX_DAYS);
    }
}

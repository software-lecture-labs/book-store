package com.bookstore.app;

import com.bookstore.catalog.api.BookOffer;
import com.bookstore.catalog.api.StockFacade;
import com.bookstore.customer.domain.BookCatalog;
import com.bookstore.shared.kernel.identity.BookId;

import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Answers the customer module's {@link BookCatalog} port from the catalog's API (ADR-0025). It lives
 * in {@code app} because only the composition root sees both modules; the customer module stays
 * free of the catalog.
 */
@ApplicationScoped
public class CatalogBookAdapter implements BookCatalog {

    private final StockFacade stock;

    /**
     * Creates the adapter.
     *
     * @param stock the catalog's offers
     */
    @Inject
    public CatalogBookAdapter(StockFacade stock) {
        this.stock = stock;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected CatalogBookAdapter() {
        this(null);
    }

    @Override
    public boolean isOnSale(BookId bookId) {
        return stock.offers(List.of(bookId)).stream().anyMatch(BookOffer::active);
    }
}

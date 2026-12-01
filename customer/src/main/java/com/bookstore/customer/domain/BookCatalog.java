package com.bookstore.customer.domain;

import com.bookstore.shared.kernel.identity.BookId;

/**
 * What the customer module needs to know about books: only whether one is on sale, before a
 * customer keeps it as a favorite (ACC-10).
 *
 * <p>It is a port (ADR-0025): the customer module does not depend on the catalog module, so the
 * {@code app} module, which sees both, provides the adapter that asks the catalog's API.
 */
public interface BookCatalog {

    /**
     * Tells whether a book exists and is sold.
     *
     * @param bookId the book
     * @return {@code false} for an unknown or deactivated book
     */
    boolean isOnSale(BookId bookId);
}

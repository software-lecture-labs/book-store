package com.bookstore.customer.api;

import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.paging.Page;
import com.bookstore.shared.kernel.paging.PageRequest;

/**
 * A signed-in customer's favorite books (ACC-10). The list holds book ids only; the pages show the
 * books through the catalog's API.
 */
public interface FavoriteFacade {

    /**
     * Keeps a book as a favorite. Adding a book that is already there changes nothing.
     *
     * @param customerId the customer
     * @param bookId     the book
     * @throws com.bookstore.shared.kernel.error.NotFoundException      if the book is unknown or no longer sold
     * @throws com.bookstore.shared.kernel.error.RuleViolationException if the list is full
     *                                                                  ({@code favorite.limit-reached})
     */
    void add(CustomerId customerId, BookId bookId);

    /**
     * Takes a book off the favorites. Removing a book that is not there changes nothing, so a
     * book that has gone off sale can still be removed.
     *
     * @param customerId the customer
     * @param bookId     the book
     */
    void remove(CustomerId customerId, BookId bookId);

    /**
     * Returns one page of the favorites, the most recently added first.
     *
     * @param customerId the customer
     * @param page       the page wanted
     * @return the book ids
     */
    Page<BookId> favorites(CustomerId customerId, PageRequest page);
}

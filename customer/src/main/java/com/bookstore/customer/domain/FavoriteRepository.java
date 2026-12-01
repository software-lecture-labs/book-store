package com.bookstore.customer.domain;

import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.paging.Page;
import com.bookstore.shared.kernel.paging.PageRequest;

import java.time.Instant;

/**
 * Stores each customer's favorite books (ACC-10) as pairs of ids: the customer module does not own
 * books, so it keeps only the {@link BookId} the catalog gave them.
 */
public interface FavoriteRepository {

    /**
     * Locks a customer's favorite list until the transaction ends, so that two requests of the same
     * customer cannot both pass the {@link FavoritePolicy} limit with the last free place.
     *
     * @param customerId the customer
     * @return {@code false} if there is no such customer
     */
    boolean lockList(CustomerId customerId);

    /**
     * Tells whether a book is among a customer's favorites.
     *
     * @param customerId the customer
     * @param bookId     the book
     * @return {@code true} if it is
     */
    boolean contains(CustomerId customerId, BookId bookId);

    /**
     * Counts a customer's favorites.
     *
     * @param customerId the customer
     * @return how many books the customer keeps
     */
    int count(CustomerId customerId);

    /**
     * Adds a book that is not yet among the customer's favorites.
     *
     * @param customerId the customer
     * @param bookId     the book
     * @param addedAt    when it was added; the list shows the newest first
     */
    void add(CustomerId customerId, BookId bookId, Instant addedAt);

    /**
     * Takes a book off a customer's favorites.
     *
     * @param customerId the customer
     * @param bookId     the book
     * @return {@code false} if it was not among them
     */
    boolean remove(CustomerId customerId, BookId bookId);

    /**
     * Returns one page of a customer's favorites, the most recently added first.
     *
     * @param customerId the customer
     * @param page       the page wanted
     * @return the book ids
     */
    Page<BookId> findByCustomer(CustomerId customerId, PageRequest page);
}

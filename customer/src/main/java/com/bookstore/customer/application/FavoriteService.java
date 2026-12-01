package com.bookstore.customer.application;

import com.bookstore.customer.api.FavoriteFacade;
import com.bookstore.customer.domain.BookCatalog;
import com.bookstore.customer.domain.FavoritePolicy;
import com.bookstore.customer.domain.FavoriteRepository;
import com.bookstore.shared.kernel.error.NotFoundException;
import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.paging.Page;
import com.bookstore.shared.kernel.paging.PageRequest;
import com.bookstore.shared.kernel.transaction.TransactionRunner;

import java.time.Clock;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * A customer's favorite books (ACC-10). Adding and removing are idempotent, so a repeated or
 * doubled request leaves the list as one request would.
 */
@ApplicationScoped
public class FavoriteService implements FavoriteFacade {

    private final FavoriteRepository favorites;
    private final BookCatalog books;
    private final TransactionRunner transactions;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param favorites    where favorites are stored
     * @param books        tells whether a book is on sale
     * @param transactions runs each change in a transaction
     * @param clock        the time a favorite is added
     */
    @Inject
    public FavoriteService(FavoriteRepository favorites, BookCatalog books, TransactionRunner transactions,
                           Clock clock) {
        this.favorites = favorites;
        this.books = books;
        this.transactions = transactions;
        this.clock = clock;
    }

    /** For the CDI container's proxy only. */
    protected FavoriteService() {
        this(null, null, null, null);
    }

    @Override
    public void add(CustomerId customerId, BookId bookId) {
        transactions.inTransaction(() -> {
            if (!favorites.lockList(customerId)) {
                throw new NotFoundException("Customer", customerId);
            }
            if (favorites.contains(customerId, bookId)) {
                return null;
            }
            FavoritePolicy.checkRoomForOneMore(favorites.count(customerId));
            if (!books.isOnSale(bookId)) {
                throw new NotFoundException("Book", bookId);
            }
            favorites.add(customerId, bookId, clock.instant());
            return null;
        });
    }

    @Override
    public void remove(CustomerId customerId, BookId bookId) {
        transactions.inTransaction(() -> favorites.remove(customerId, bookId));
    }

    @Override
    public Page<BookId> favorites(CustomerId customerId, PageRequest page) {
        return favorites.findByCustomer(customerId, page);
    }
}

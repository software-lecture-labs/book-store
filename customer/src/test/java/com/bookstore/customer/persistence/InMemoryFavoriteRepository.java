package com.bookstore.customer.persistence;

import com.bookstore.customer.domain.CustomerRepository;
import com.bookstore.customer.domain.FavoriteRepository;
import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.paging.Page;
import com.bookstore.shared.kernel.paging.PageRequest;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Favorites in memory, for fast tests. It passes the same {@code FavoriteRepositoryContract} as the
 * JDBC implementation; a single test thread needs no real lock.
 */
public class InMemoryFavoriteRepository implements FavoriteRepository {

    private final CustomerRepository customers;
    private final Map<CustomerId, Map<BookId, Instant>> favorites = new HashMap<>();

    /**
     * Creates an empty store.
     *
     * @param customers the customers whose lists may be locked
     */
    public InMemoryFavoriteRepository(CustomerRepository customers) {
        this.customers = customers;
    }

    @Override
    public boolean lockList(CustomerId customerId) {
        return customers.findById(customerId).isPresent();
    }

    @Override
    public boolean contains(CustomerId customerId, BookId bookId) {
        return listOf(customerId).containsKey(bookId);
    }

    @Override
    public int count(CustomerId customerId) {
        return listOf(customerId).size();
    }

    @Override
    public void add(CustomerId customerId, BookId bookId, Instant addedAt) {
        if (favorites.computeIfAbsent(customerId, id -> new HashMap<>()).putIfAbsent(bookId, addedAt) != null) {
            throw new IllegalStateException("Book " + bookId + " is already a favorite; check contains() first");
        }
    }

    @Override
    public boolean remove(CustomerId customerId, BookId bookId) {
        return listOf(customerId).remove(bookId) != null;
    }

    @Override
    public Page<BookId> findByCustomer(CustomerId customerId, PageRequest page) {
        List<BookId> newestFirst = listOf(customerId).entrySet().stream()
                .sorted(Map.Entry.<BookId, Instant>comparingByValue()
                        .thenComparing(entry -> entry.getKey().value(), Comparator.naturalOrder())
                        .reversed())
                .map(Map.Entry::getKey)
                .toList();
        return Page.fromList(newestFirst, page);
    }

    private Map<BookId, Instant> listOf(CustomerId customerId) {
        return favorites.getOrDefault(customerId, new HashMap<>());
    }
}

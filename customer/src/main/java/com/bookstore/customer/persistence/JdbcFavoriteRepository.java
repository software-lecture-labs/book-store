package com.bookstore.customer.persistence;

import com.bookstore.customer.domain.FavoriteRepository;
import com.bookstore.shared.jdbc.JdbcExecutor;
import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.paging.Page;
import com.bookstore.shared.kernel.paging.PageRequest;

import java.time.Instant;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Stores favorites in the {@code favorites} table (customer migration V2). The list is locked
 * through the customer's {@code users} row, which every customer has exactly once.
 */
@ApplicationScoped
public class JdbcFavoriteRepository implements FavoriteRepository {

    private final JdbcExecutor jdbc;

    /**
     * Creates the repository.
     *
     * @param jdbc runs the SQL
     */
    @Inject
    public JdbcFavoriteRepository(JdbcExecutor jdbc) {
        this.jdbc = jdbc;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected JdbcFavoriteRepository() {
        this(null);
    }

    @Override
    public boolean lockList(CustomerId customerId) {
        return jdbc.exists("SELECT id FROM users WHERE id = ? FOR UPDATE", customerId);
    }

    @Override
    public boolean contains(CustomerId customerId, BookId bookId) {
        return jdbc.exists("SELECT 1 FROM favorites WHERE user_id = ? AND book_id = ?", customerId, bookId);
    }

    @Override
    public int count(CustomerId customerId) {
        return Math.toIntExact(jdbc.queryForLong("SELECT COUNT(*) FROM favorites WHERE user_id = ?", customerId));
    }

    @Override
    public void add(CustomerId customerId, BookId bookId, Instant addedAt) {
        jdbc.update("INSERT INTO favorites (user_id, book_id, added_at) VALUES (?, ?, ?)", customerId, bookId, addedAt);
    }

    @Override
    public boolean remove(CustomerId customerId, BookId bookId) {
        return jdbc.update("DELETE FROM favorites WHERE user_id = ? AND book_id = ?", customerId, bookId) == 1;
    }

    @Override
    public Page<BookId> findByCustomer(CustomerId customerId, PageRequest page) {
        long total = jdbc.queryForLong("SELECT COUNT(*) FROM favorites WHERE user_id = ?", customerId);
        if (total == 0) {
            return Page.empty(page);
        }
        List<BookId> ids = jdbc.query("SELECT book_id FROM favorites WHERE user_id = ? "
                        + "ORDER BY added_at DESC, book_id DESC LIMIT ? OFFSET ?",
                row -> BookId.of(row.getLong(1)), customerId, page.size(), page.offset());
        return new Page<>(ids, page, total);
    }
}

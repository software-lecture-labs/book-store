package com.bookstore.customer.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.bookstore.customer.domain.BookCatalog;
import com.bookstore.customer.domain.FavoritePolicy;
import com.bookstore.customer.persistence.CustomerDb;
import com.bookstore.customer.persistence.JdbcFavoriteRepository;
import com.bookstore.shared.jdbc.JdbcExecutor;
import com.bookstore.shared.jdbc.JdbcTransactionRunner;
import com.bookstore.shared.jdbc.TestDatabase;
import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.testing.TestClock;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

/**
 * Two requests of the same customer adding favorites at the same moment, each on its own connection
 * (ACC-10): the lock on the customer's list lets them in one after the other, so the limit holds and
 * the same book is stored once, without a duplicate-key error.
 */
abstract class FavoriteRaceContract {

    private static final BookCatalog EVERY_BOOK_ON_SALE = id -> true;

    private final TestDatabase database = newDatabase();
    private final CustomerId ayse = new CustomerDb(database).customer("ayse@example.com").id();

    /** @return a fresh database with the customer tables */
    protected abstract TestDatabase newDatabase();

    @Test
    void twoRequestsCannotBothTakeTheLastFreePlace() throws Exception {
        FavoriteService setUp = service();
        for (long book = 1; book < FavoritePolicy.MAX_FAVORITES; book++) {
            setUp.add(ayse, BookId.of(book));
        }

        List<Throwable> failures = race(BookId.of(1_001), BookId.of(1_002));

        assertThat(count()).isEqualTo(FavoritePolicy.MAX_FAVORITES);
        assertThat(failures).singleElement().isInstanceOfSatisfying(RuleViolationException.class,
                error -> assertThat(error.code()).isEqualTo(FavoritePolicy.LIMIT_REACHED));
    }

    @Test
    void theSameBookAddedTwiceAtOnceIsStoredOnce() throws Exception {
        List<Throwable> failures = race(BookId.of(7), BookId.of(7));

        assertThat(failures).isEmpty();
        assertThat(count()).isEqualTo(1);
    }

    /** Runs one add per book, each from a server of its own, all released at the same moment. */
    private List<Throwable> race(BookId... books) throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        List<Callable<Void>> requests = new ArrayList<>();
        for (BookId book : books) {
            FavoriteService server = service();
            requests.add(() -> {
                start.await();
                server.add(ayse, book);
                return null;
            });
        }
        List<Throwable> failures = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(books.length)) {
            List<Future<Void>> runs = requests.stream().map(pool::submit).toList();
            start.countDown();
            for (Future<Void> run : runs) {
                try {
                    run.get();
                } catch (ExecutionException e) {
                    failures.add(e.getCause());
                }
            }
        }
        return failures;
    }

    /** A server of its own: its own transactions and repository over the shared database. */
    private FavoriteService service() {
        JdbcTransactionRunner transactions = new JdbcTransactionRunner(database.dataSource());
        return new FavoriteService(new JdbcFavoriteRepository(new JdbcExecutor(transactions)), EVERY_BOOK_ON_SALE,
                transactions, TestClock.CLOCK);
    }

    private long count() {
        return database.jdbc().queryForLong("SELECT COUNT(*) FROM favorites WHERE user_id = ?", ayse);
    }
}

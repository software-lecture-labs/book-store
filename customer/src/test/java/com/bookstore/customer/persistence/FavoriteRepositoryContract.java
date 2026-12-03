package com.bookstore.customer.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.bookstore.customer.domain.Customer;
import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.paging.Page;
import com.bookstore.shared.kernel.paging.PageRequest;
import com.bookstore.shared.kernel.testing.TestClock;

import java.time.Instant;

import org.junit.jupiter.api.Test;

/**
 * The contract of the favorite repository (ACC-10, ADR-0008): the in-memory, H2 and PostgreSQL
 * implementations must all pass these tests.
 */
abstract class FavoriteRepositoryContract {

    private static final Instant NOW = TestClock.NOW;

    protected final CustomerDb db = newDb();
    private final CustomerId ayse = db.customer("ayse@example.com").id();
    private final CustomerId mehmet = db.customer("mehmet@example.com").id();

    /** @return a fresh, empty repository of the implementation under test */
    protected abstract CustomerDb newDb();

    @Test
    void favoritesAreListedNewestFirstAndPerCustomer() {
        db.favorites.add(ayse, BookId.of(3), NOW);
        db.favorites.add(ayse, BookId.of(1), NOW.plusSeconds(60));
        db.favorites.add(ayse, BookId.of(2), NOW.plusSeconds(60));
        db.favorites.add(mehmet, BookId.of(3), NOW);

        Page<BookId> page = db.favorites.findByCustomer(ayse, PageRequest.first());

        assertThat(page.content()).containsExactly(BookId.of(2), BookId.of(1), BookId.of(3));
        assertThat(page.totalElements()).isEqualTo(3);
        assertThat(db.favorites.count(ayse)).isEqualTo(3);
        assertThat(db.favorites.count(mehmet)).isEqualTo(1);
    }

    @Test
    void pagesSplitTheList() {
        for (long book = 1; book <= 5; book++) {
            db.favorites.add(ayse, BookId.of(book), NOW.plusSeconds(book));
        }

        Page<BookId> second = db.favorites.findByCustomer(ayse, new PageRequest(1, 2));

        assertThat(second.content()).containsExactly(BookId.of(3), BookId.of(2));
        assertThat(second.totalPages()).isEqualTo(3);
    }

    @Test
    void anEmptyListIsAnEmptyPage() {
        Page<BookId> page = db.favorites.findByCustomer(ayse, PageRequest.first());

        assertThat(page.content()).isEmpty();
        assertThat(page.totalElements()).isZero();
    }

    @Test
    void containsAndRemoveSeeOnlyTheCustomersOwnList() {
        db.favorites.add(ayse, BookId.of(3), NOW);

        assertThat(db.favorites.contains(ayse, BookId.of(3))).isTrue();
        assertThat(db.favorites.contains(mehmet, BookId.of(3))).isFalse();
        assertThat(db.favorites.remove(mehmet, BookId.of(3))).isFalse();
        assertThat(db.favorites.remove(ayse, BookId.of(3))).isTrue();
        assertThat(db.favorites.remove(ayse, BookId.of(3))).isFalse();
        assertThat(db.favorites.contains(ayse, BookId.of(3))).isFalse();
    }

    @Test
    void onlyAStoredCustomersListCanBeLocked() {
        Customer stored = db.customers.findById(ayse).orElseThrow();

        assertThat(db.favorites.lockList(stored.id())).isTrue();
        assertThat(db.favorites.lockList(CustomerId.of(999_999))).isFalse();
    }
}

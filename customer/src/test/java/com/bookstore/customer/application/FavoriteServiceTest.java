package com.bookstore.customer.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.customer.domain.FavoritePolicy;
import com.bookstore.shared.kernel.error.NotFoundException;
import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.paging.PageRequest;

import org.junit.jupiter.api.Test;

/** A customer's favorite books (ACC-10). */
class FavoriteServiceTest {

    private final CustomerShop shop = new CustomerShop();
    private final CustomerId ayse = shop.customer("ayse@example.com");
    private final CustomerId mehmet = shop.customer("mehmet@example.com");

    @Test
    void favoritesAreListedNewestFirstAndBelongToOneCustomer() {
        shop.favorites.add(ayse, BookId.of(3));
        shop.favorites.add(ayse, BookId.of(1));

        assertThat(shop.favorites.favorites(ayse, PageRequest.first()).content())
                .containsExactly(BookId.of(1), BookId.of(3));
        assertThat(shop.favorites.favorites(mehmet, PageRequest.first()).content()).isEmpty();
    }

    @Test
    void addingABookTwiceKeepsItOnce() {
        shop.favorites.add(ayse, BookId.of(3));

        shop.favorites.add(ayse, BookId.of(3));

        assertThat(shop.favorites.favorites(ayse, PageRequest.first()).content()).containsExactly(BookId.of(3));
    }

    @Test
    void removingIsIdempotent() {
        shop.favorites.add(ayse, BookId.of(3));

        shop.favorites.remove(ayse, BookId.of(3));
        shop.favorites.remove(ayse, BookId.of(3));

        assertThat(shop.favorites.favorites(ayse, PageRequest.first()).content()).isEmpty();
    }

    @Test
    void onlyBooksOnSaleCanBeAdded() {
        shop.booksOffSale.add(BookId.of(4));

        assertThatThrownBy(() -> shop.favorites.add(ayse, BookId.of(4))).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> shop.favorites.add(ayse, BookId.of(CustomerShop.LAST_BOOK + 1)))
                .isInstanceOf(NotFoundException.class);
        assertThat(shop.favorites.favorites(ayse, PageRequest.first()).content()).isEmpty();
    }

    @Test
    void aBookThatWentOffSaleStaysUntilTheCustomerRemovesIt() {
        shop.favorites.add(ayse, BookId.of(4));
        shop.booksOffSale.add(BookId.of(4));

        shop.favorites.add(ayse, BookId.of(4));
        assertThat(shop.favorites.favorites(ayse, PageRequest.first()).content()).containsExactly(BookId.of(4));

        shop.favorites.remove(ayse, BookId.of(4));
        assertThat(shop.favorites.favorites(ayse, PageRequest.first()).content()).isEmpty();
    }

    @Test
    void theListHoldsAtMostTheLimit() {
        for (long book = 1; book <= FavoritePolicy.MAX_FAVORITES; book++) {
            shop.favorites.add(ayse, BookId.of(book));
        }

        assertThatThrownBy(() -> shop.favorites.add(ayse, BookId.of(FavoritePolicy.MAX_FAVORITES + 1)))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        error -> assertThat(error.code()).isEqualTo(FavoritePolicy.LIMIT_REACHED));
        shop.favorites.add(ayse, BookId.of(1));
        shop.favorites.add(mehmet, BookId.of(1));
        assertThat(shop.favoriteStore.count(ayse)).isEqualTo(FavoritePolicy.MAX_FAVORITES);
    }

    @Test
    void anUnknownCustomerHasNoListToAddTo() {
        assertThatThrownBy(() -> shop.favorites.add(CustomerId.of(999_999), BookId.of(1)))
                .isInstanceOf(NotFoundException.class);
    }
}

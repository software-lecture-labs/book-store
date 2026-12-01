package com.bookstore.customer.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.bookstore.customer.application.CustomerShop;
import com.bookstore.customer.domain.FavoritePolicy;
import com.bookstore.shared.kernel.identity.BookId;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.web.HttpTestClient;
import com.bookstore.shared.web.RestTestServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** A customer's favorite books over HTTP (ACC-10). */
class FavoriteResourceTest {

    private final CustomerShop shop = new CustomerShop();
    private final CustomerId ayse = shop.customer("ayse@example.com");
    private final RestTestServer server = RestTestServer.start(new AccountAuthenticator(shop.accounts),
            new FavoriteResource(shop.favorites));
    private final HttpTestClient anonymous = server.client();
    private final HttpTestClient ayseClient = anonymous.as("ayse@example.com", CustomerShop.PASSWORD);

    @AfterEach
    void stop() {
        server.close();
    }

    @Test
    void onlyASignedInCustomerHasFavorites() {
        assertThat(anonymous.get("/api/v1/me/favorites").status()).isEqualTo(401);
        assertThat(anonymous.put("/api/v1/me/favorites/3", "").status()).isEqualTo(401);
    }

    @Test
    void addingAndRemovingAreIdempotent() {
        assertThat(ayseClient.put("/api/v1/me/favorites/3", "").status()).isEqualTo(204);
        assertThat(ayseClient.put("/api/v1/me/favorites/3", "").status()).isEqualTo(204);
        assertThat(ayseClient.put("/api/v1/me/favorites/5", "").status()).isEqualTo(204);

        HttpTestClient.Reply list = ayseClient.get("/api/v1/me/favorites");
        assertThat(list.status()).isEqualTo(200);
        assertThat(list.json().get("totalElements").asLong()).isEqualTo(2);
        assertThat(list.json().get("content").get(0).asLong()).isEqualTo(5);

        assertThat(ayseClient.delete("/api/v1/me/favorites/3").status()).isEqualTo(204);
        assertThat(ayseClient.delete("/api/v1/me/favorites/3").status()).isEqualTo(204);
        assertThat(ayseClient.get("/api/v1/me/favorites").json().get("totalElements").asLong()).isEqualTo(1);
    }

    @Test
    void aBookThatIsNotSoldIsNotFound() {
        shop.booksOffSale.add(BookId.of(4));

        HttpTestClient.Reply answer = ayseClient.put("/api/v1/me/favorites/4", "");

        assertThat(answer.status()).isEqualTo(404);
        assertThat(answer.code()).isEqualTo("not-found");
    }

    @Test
    void aFullListIsARuleViolation() {
        for (long book = 1; book <= FavoritePolicy.MAX_FAVORITES; book++) {
            shop.favorites.add(ayse, BookId.of(book));
        }

        HttpTestClient.Reply answer = ayseClient.put("/api/v1/me/favorites/" + (FavoritePolicy.MAX_FAVORITES + 1), "");

        assertThat(answer.status()).isEqualTo(422);
        assertThat(answer.code()).isEqualTo(FavoritePolicy.LIMIT_REACHED);
    }

    @Test
    void aMalformedBookIdIsABadRequest() {
        assertThat(ayseClient.put("/api/v1/me/favorites/abc", "").status()).isEqualTo(400);
    }
}

package com.bookstore.customer.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.bookstore.customer.application.CustomerShop;
import com.bookstore.customer.application.PasswordResetService;
import com.bookstore.customer.domain.PasswordReset;
import com.bookstore.customer.domain.PasswordResetRequested;
import com.bookstore.customer.persistence.InMemoryPasswordResetRepository;
import com.bookstore.shared.kernel.task.BackgroundTasks;
import com.bookstore.shared.kernel.testing.RecordingNotifier;
import com.bookstore.shared.web.HttpTestClient;
import com.bookstore.shared.web.RestTestServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Resetting a forgotten password over HTTP, as a visitor (ACC-9). */
class PasswordResetResourceTest {

    private final CustomerShop shop = new CustomerShop();
    private final RecordingNotifier notifier = new RecordingNotifier();
    private final PasswordResetService resets = new PasswordResetService(shop.customers,
            new InMemoryPasswordResetRepository(), shop.passwordHasher, notifier, shop.transactions,
            BackgroundTasks.inline(), CustomerShop.CLOCK);
    private final RestTestServer server = RestTestServer.start(new AccountAuthenticator(shop.accounts),
            new PasswordResetResource(resets), new AccountResource(shop.accounts));
    private final HttpTestClient visitor = server.client();

    @AfterEach
    void stop() {
        server.close();
    }

    @Test
    void aVisitorChoosesANewPasswordWithTheLink() {
        shop.customer("ayse@example.com");

        assertThat(visitor.post("/api/v1/password-resets", "{\"email\": \"ayse@example.com\"}").status()).isEqualTo(202);
        String link = ((PasswordResetRequested) notifier.events().getLast()).link();
        String token = link.substring(PasswordResetService.RESET_PAGE.length());
        String reset = "{\"token\": \"" + token + "\", \"newPassword\": \"yeniSifre1\"}";

        assertThat(visitor.put("/api/v1/password-resets", "{\"token\": \"" + token + "\", \"newPassword\": \"short\"}")
                .status()).isEqualTo(422);
        assertThat(visitor.put("/api/v1/password-resets", reset).status()).isEqualTo(204);
        assertThat(visitor.as("ayse@example.com", "yeniSifre1").get("/api/v1/me").status()).isEqualTo(200);

        HttpTestClient.Reply again = visitor.put("/api/v1/password-resets", reset);
        assertThat(again.status()).isEqualTo(422);
        assertThat(again.code()).isEqualTo(PasswordReset.INVALID);
    }

    @Test
    void theAnswerDoesNotTellWhetherTheAddressIsRegistered() {
        assertThat(visitor.post("/api/v1/password-resets", "{\"email\": \"nobody@example.com\"}").status())
                .isEqualTo(202);
        assertThat(notifier.events()).isEmpty();
        assertThat(visitor.post("/api/v1/password-resets", "{\"email\": \"not-an-address\"}").status()).isEqualTo(400);
        assertThat(visitor.put("/api/v1/password-resets", "{\"newPassword\": \"yeniSifre1\"}").status()).isEqualTo(400);
    }
}

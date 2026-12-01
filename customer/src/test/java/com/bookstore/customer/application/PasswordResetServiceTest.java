package com.bookstore.customer.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.customer.domain.PasswordReset;
import com.bookstore.customer.domain.PasswordResetRepository;
import com.bookstore.customer.domain.PasswordResetRequested;
import com.bookstore.customer.persistence.InMemoryPasswordResetRepository;
import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.error.ValidationException;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.task.BackgroundTasks;
import com.bookstore.shared.kernel.testing.RecordingNotifier;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class PasswordResetServiceTest {

    private final CustomerShop shop = new CustomerShop();
    private final InMemoryPasswordResetRepository resets = new InMemoryPasswordResetRepository();
    private final RecordingNotifier notifier = new RecordingNotifier();
    private final PasswordResetService service = serviceAt(CustomerShop.CLOCK);

    private PasswordResetService serviceAt(Clock clock) {
        return new PasswordResetService(shop.customers, resets, shop.passwordHasher, notifier, shop.transactions,
                BackgroundTasks.inline(), clock);
    }

    private String requestToken(String email) {
        service.requestReset(email);
        PasswordResetRequested sent = (PasswordResetRequested) notifier.events().getLast();
        assertThat(sent.link()).startsWith(PasswordResetService.RESET_PAGE);
        return sent.link().substring(PasswordResetService.RESET_PAGE.length());
    }

    @Test
    void theLinkSetsANewPasswordOnce() {
        CustomerId ayse = shop.customer("ayse@example.com");

        String token = requestToken("AYSE@example.com");
        PasswordResetRequested sent = (PasswordResetRequested) notifier.events().getLast();
        assertThat(sent.customerId()).isEqualTo(ayse);
        assertThat(sent.email()).isEqualTo("ayse@example.com");
        assertThat(sent.expiresAt()).isEqualTo(CustomerShop.CLOCK.instant().plus(PasswordReset.VALIDITY));

        service.resetPassword(token, "yeniSifre1");

        assertThat(shop.accounts.authenticate("ayse@example.com", "yeniSifre1")).isPresent();
        assertThat(shop.accounts.authenticate("ayse@example.com", CustomerShop.PASSWORD)).isEmpty();
        assertThatThrownBy(() -> service.resetPassword(token, "baskaSifre2"))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        e -> assertThat(e.code()).isEqualTo(PasswordReset.INVALID));
    }

    @Test
    void usingOneLinkCancelsTheOthers() {
        shop.customer("ayse@example.com");
        String first = requestToken("ayse@example.com");
        String second = requestToken("ayse@example.com");

        service.resetPassword(second, "yeniSifre1");

        assertThatThrownBy(() -> service.resetPassword(first, "baskaSifre2")).isInstanceOf(RuleViolationException.class);
    }

    @Test
    void anExpiredLinkIsRefused() {
        shop.customer("ayse@example.com");
        String token = requestToken("ayse@example.com");

        assertThatThrownBy(() -> serviceAt(Clock.offset(CustomerShop.CLOCK, Duration.ofMinutes(31)))
                .resetPassword(token, "yeniSifre1"))
                .isInstanceOf(RuleViolationException.class);
        assertThat(shop.accounts.authenticate("ayse@example.com", CustomerShop.PASSWORD)).isPresent();
    }

    @Test
    void unknownAddressesAndDisabledAccountsGetNoLinkAndNoError() {
        CustomerId ayse = shop.customer("ayse@example.com");
        shop.admin.setActive(ayse, false);

        service.requestReset("nobody@example.com");
        service.requestReset("not an address");
        service.requestReset(null);
        service.requestReset("ayse@example.com");

        assertThat(notifier.events()).isEmpty();
    }

    @Test
    void theNewPasswordFollowsThePolicyAndTheTokenMustBeKnown() {
        shop.customer("ayse@example.com");
        String token = requestToken("ayse@example.com");

        assertThatThrownBy(() -> service.resetPassword(token, "short")).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.resetPassword("made-up-token", "yeniSifre1"))
                .isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> service.resetPassword(null, "yeniSifre1")).isInstanceOf(RuleViolationException.class);
        service.resetPassword(token, "yeniSifre1");
    }

    @Test
    void theRequestIsAnsweredBeforeTheAddressIsEvenLookedUp() {
        shop.customer("ayse@example.com");
        List<Runnable> handedOff = new ArrayList<>();
        PasswordResetService later = new PasswordResetService(shop.customers, resets, shop.passwordHasher, notifier,
                shop.transactions, handedOff::add, CustomerShop.CLOCK);

        later.requestReset("ayse@example.com");
        later.requestReset("nobody@example.com");

        assertThat(handedOff).hasSize(2);
        assertThat(notifier.events()).isEmpty();
        handedOff.forEach(Runnable::run);
        assertThat(notifier.events()).singleElement().isInstanceOf(PasswordResetRequested.class);
    }

    @Test
    void aCustomerGetsNoMoreThanThreeOpenLinks() {
        CustomerId ayse = shop.customer("ayse@example.com");

        for (int i = 0; i < 5; i++) {
            service.requestReset("ayse@example.com");
        }

        assertThat(notifier.events()).hasSize(PasswordReset.MAX_OPEN);
        assertThat(resets.countFor(ayse)).isEqualTo(PasswordReset.MAX_OPEN);
    }

    @Test
    void expiredLinksAreRemovedAndMakeRoomForNewOnes() {
        CustomerId ayse = shop.customer("ayse@example.com");
        for (int i = 0; i < PasswordReset.MAX_OPEN; i++) {
            service.requestReset("ayse@example.com");
        }

        serviceAt(Clock.offset(CustomerShop.CLOCK, PasswordReset.VALIDITY)).requestReset("ayse@example.com");

        assertThat(resets.countFor(ayse)).isEqualTo(1);
        assertThat(notifier.events()).hasSize(PasswordReset.MAX_OPEN + 1);
    }

    @Test
    void ofTwoRequestsWithTheSameLinkOnlyOneChangesThePassword() {
        shop.customer("ayse@example.com");
        String token = requestToken("ayse@example.com");
        // The second request read the reset before the first one removed it.
        PasswordReset seenBeforehand = resets.findByTokenHash(PasswordReset.hashOf(token)).orElseThrow();
        PasswordResetRepository lateReader = new InMemoryPasswordResetRepository() {
            @Override
            public Optional<PasswordReset> findByTokenHash(String tokenHash) {
                return Optional.of(seenBeforehand);
            }

            @Override
            public boolean remove(String tokenHash) {
                return resets.remove(tokenHash);
            }
        };
        PasswordResetService second = new PasswordResetService(shop.customers, lateReader, shop.passwordHasher,
                notifier, shop.transactions, BackgroundTasks.inline(), CustomerShop.CLOCK);

        service.resetPassword(token, "yeniSifre1");

        assertThatThrownBy(() -> second.resetPassword(token, "saldirgan99"))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        e -> assertThat(e.code()).isEqualTo(PasswordReset.INVALID));
        assertThat(shop.accounts.authenticate("ayse@example.com", "yeniSifre1")).isPresent();
    }

    @Test
    void aResetEndsTheSessionsSignedInWithTheOldPassword() {
        CustomerId ayse = shop.customer("ayse@example.com");
        String before = shop.accounts.sessionStamp(ayse).orElseThrow();

        service.resetPassword(requestToken("ayse@example.com"), "yeniSifre1");

        assertThat(shop.accounts.sessionStamp(ayse)).isPresent().get().isNotEqualTo(before);
    }
}

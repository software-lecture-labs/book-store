package com.bookstore.customer.domain;

import static com.bookstore.shared.kernel.testing.TestClock.CLOCK;
import static com.bookstore.shared.kernel.testing.TestClock.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.error.ValidationException;
import com.bookstore.shared.kernel.identity.CustomerId;

import java.time.Clock;
import java.time.Duration;

import org.junit.jupiter.api.Test;

class PasswordResetTest {

    private final PasswordReset reset = PasswordReset.issue(CustomerId.of(7), "secret-token", CLOCK);

    @Test
    void keepsOnlyTheHashOfTheTokenAndLastsHalfAnHour() {
        assertThat(reset.tokenHash()).hasSize(64).isEqualTo(PasswordReset.hashOf("secret-token"))
                .doesNotContain("secret-token");
        assertThat(PasswordReset.hashOf("other-token")).isNotEqualTo(reset.tokenHash());
        assertThat(reset.customerId()).isEqualTo(CustomerId.of(7));
        assertThat(reset.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
    }

    @Test
    void canBeUsedUntilItExpires() {
        reset.requireUnexpired(Clock.offset(CLOCK, Duration.ofMinutes(29)));

        assertThatThrownBy(() -> reset.requireUnexpired(Clock.offset(CLOCK, Duration.ofMinutes(30))))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        e -> assertThat(e.code()).isEqualTo(PasswordReset.INVALID));
    }

    @Test
    void anExpiredResetIsRefused() {
        PasswordReset stored = PasswordReset.reconstitute(reset.tokenHash(), reset.customerId(), reset.expiresAt());

        assertThatThrownBy(() -> stored.requireUnexpired(Clock.offset(CLOCK, PasswordReset.VALIDITY)))
                .isInstanceOf(RuleViolationException.class);
    }

    @Test
    void anEmptyTokenIsNotHashed() {
        assertThatThrownBy(() -> PasswordReset.hashOf(" ")).isInstanceOf(ValidationException.class);
    }
}

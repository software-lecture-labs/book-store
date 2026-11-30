package com.bookstore.customer.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.bookstore.customer.domain.Customer;
import com.bookstore.customer.domain.PasswordReset;
import com.bookstore.shared.kernel.testing.TestClock;

import org.junit.jupiter.api.Test;

/** The contract of the password reset repository (ACC-9) on every implementation. */
abstract class PasswordResetRepositoryContract {

    protected final CustomerDb db = newDb();

    /** @return a fresh, empty database of the implementation under test */
    protected abstract CustomerDb newDb();

    @Test
    void aResetIsFoundByItsTokenHashOnly() {
        Customer ayse = db.customer("ayse@example.com");
        PasswordReset reset = PasswordReset.issue(ayse.id(), "token-1", TestClock.CLOCK);

        db.resets.add(reset);

        assertThat(db.resets.findByTokenHash(PasswordReset.hashOf("token-1"))).hasValueSatisfying(found -> {
            assertThat(found.customerId()).isEqualTo(ayse.id());
            assertThat(found.expiresAt()).isEqualTo(TestClock.NOW.plus(PasswordReset.VALIDITY));
        });
        assertThat(db.resets.findByTokenHash(PasswordReset.hashOf("token-2"))).isEmpty();
    }

    @Test
    void removingACustomersResetsLeavesTheOthers() {
        Customer ayse = db.customer("ayse@example.com");
        Customer mehmet = db.customer("mehmet@example.com");
        db.resets.add(PasswordReset.issue(ayse.id(), "ayse-1", TestClock.CLOCK));
        db.resets.add(PasswordReset.issue(ayse.id(), "ayse-2", TestClock.CLOCK));
        db.resets.add(PasswordReset.issue(mehmet.id(), "mehmet-1", TestClock.CLOCK));

        db.resets.removeAllFor(ayse.id());

        assertThat(db.resets.findByTokenHash(PasswordReset.hashOf("ayse-1"))).isEmpty();
        assertThat(db.resets.findByTokenHash(PasswordReset.hashOf("ayse-2"))).isEmpty();
        assertThat(db.resets.findByTokenHash(PasswordReset.hashOf("mehmet-1"))).isPresent();
    }
}

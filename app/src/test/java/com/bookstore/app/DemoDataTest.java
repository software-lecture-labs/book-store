package com.bookstore.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.bookstore.catalog.domain.CoverImage;
import com.bookstore.catalog.persistence.InMemoryFileStorage;
import com.bookstore.shared.jdbc.JdbcExecutor;
import com.bookstore.shared.jdbc.JdbcTransactionRunner;
import com.bookstore.shared.jdbc.ModuleMigrations;
import com.bookstore.shared.jdbc.TestDatabase;
import com.bookstore.shared.kernel.testing.TestClock;

import org.junit.jupiter.api.Test;

/** The demo data gives every demo book a cover that the catalog would also accept from an upload. */
class DemoDataTest {

    private final TestDatabase database = TestDatabase.withModules(ModuleMigrations.ALL.toArray(String[]::new));

    @Test
    void everyDemoBookGetsACover() {
        Pbkdf2PasswordHasher hasher = new Pbkdf2PasswordHasher(1_000);
        BookstoreModule bookstore = new BookstoreModule(database.dataSource(), new BookstoreModule.Adapters(
                TestClock.CLOCK, DemoAdapters.approvingPayments(), hasher, event -> { }));
        InMemoryFileStorage files = new InMemoryFileStorage();

        DemoData.load(database.dataSource(), bookstore.accounts(), hasher, TestClock.CLOCK, files);

        JdbcExecutor jdbc = new JdbcExecutor(new JdbcTransactionRunner(database.dataSource()));
        assertThat(jdbc.queryForLong("SELECT COUNT(*) FROM books WHERE cover_image IS NULL")).isZero();
        assertThat(files.keys()).hasSize(8).allSatisfy(key ->
                assertThat(CoverImage.of(files.load(key).orElseThrow())).isNotNull());
    }
}

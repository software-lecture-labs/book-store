package com.bookstore.sales.persistence;

import com.bookstore.sales.domain.CouponAttempts;
import com.bookstore.shared.jdbc.JdbcExecutor;
import com.bookstore.shared.kernel.identity.CustomerId;

import java.time.Instant;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/** Keeps the coupon codes customers tried in the {@code coupon_attempts} table (ORD-13). */
@ApplicationScoped
public class JdbcCouponAttempts implements CouponAttempts {

    private final JdbcExecutor jdbc;

    /**
     * Creates the store.
     *
     * @param jdbc runs the SQL
     */
    @Inject
    public JdbcCouponAttempts(JdbcExecutor jdbc) {
        this.jdbc = jdbc;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected JdbcCouponAttempts() {
        this(null);
    }

    @Override
    public void record(CustomerId customerId, Instant at) {
        jdbc.update("INSERT INTO coupon_attempts (user_id, attempted_at) VALUES (?, ?)", customerId.value(), at);
    }

    @Override
    public int countSince(CustomerId customerId, Instant since) {
        return jdbc.query("SELECT COUNT(*) AS attempts FROM coupon_attempts WHERE user_id = ? AND attempted_at >= ?",
                row -> row.getInt("attempts"), customerId.value(), since).getFirst();
    }

    @Override
    public void forgetBefore(Instant before) {
        jdbc.update("DELETE FROM coupon_attempts WHERE attempted_at < ?", before);
    }
}

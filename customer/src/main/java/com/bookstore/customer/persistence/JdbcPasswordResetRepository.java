package com.bookstore.customer.persistence;

import com.bookstore.customer.domain.PasswordReset;
import com.bookstore.customer.domain.PasswordResetRepository;
import com.bookstore.shared.jdbc.JdbcExecutor;
import com.bookstore.shared.jdbc.RecordRowMapper;
import com.bookstore.shared.kernel.identity.CustomerId;

import java.time.Instant;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/** Stores password resets in the {@code password_resets} table (ACC-9). */
@ApplicationScoped
public class JdbcPasswordResetRepository implements PasswordResetRepository {

    private static final RecordRowMapper<ResetRow> RESETS = RecordRowMapper.of(ResetRow.class);

    private final JdbcExecutor jdbc;

    /**
     * Creates the repository.
     *
     * @param jdbc runs the SQL
     */
    @Inject
    public JdbcPasswordResetRepository(JdbcExecutor jdbc) {
        this.jdbc = jdbc;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected JdbcPasswordResetRepository() {
        this(null);
    }

    @Override
    public void add(PasswordReset reset) {
        jdbc.update("INSERT INTO password_resets (token_hash, user_id, expires_at) VALUES (?, ?, ?)",
                reset.tokenHash(), reset.customerId(), reset.expiresAt());
    }

    @Override
    public Optional<PasswordReset> findByTokenHash(String tokenHash) {
        return jdbc.query("SELECT token_hash, user_id, expires_at FROM password_resets WHERE token_hash = ?",
                RESETS, tokenHash).stream().findFirst().map(ResetRow::toReset);
    }

    @Override
    public boolean remove(String tokenHash) {
        return jdbc.update("DELETE FROM password_resets WHERE token_hash = ?", tokenHash) == 1;
    }

    @Override
    public int countFor(CustomerId customerId) {
        return (int) jdbc.queryForLong("SELECT COUNT(*) FROM password_resets WHERE user_id = ?", customerId);
    }

    @Override
    public void removeExpired(Instant now) {
        jdbc.update("DELETE FROM password_resets WHERE expires_at <= ?", now);
    }

    @Override
    public void removeAllFor(CustomerId customerId) {
        jdbc.update("DELETE FROM password_resets WHERE user_id = ?", customerId);
    }

    /** One {@code password_resets} row, read by reflection. */
    private record ResetRow(String tokenHash, long userId, Instant expiresAt) {

        PasswordReset toReset() {
            return PasswordReset.reconstitute(tokenHash, CustomerId.of(userId), expiresAt);
        }
    }
}

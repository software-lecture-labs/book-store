package com.bookstore.sales.persistence;

import com.bookstore.sales.domain.Coupon;
import com.bookstore.sales.domain.CouponRepository;
import com.bookstore.shared.jdbc.DataAccessException;
import com.bookstore.shared.jdbc.JdbcExecutor;
import com.bookstore.shared.jdbc.RowMapper;
import com.bookstore.shared.kernel.error.NotFoundException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/** Stores discount coupons in the {@code coupons} table (ORD-13). */
@ApplicationScoped
public class JdbcCouponRepository implements CouponRepository {

    private static final String COLUMNS = "code, percent_off, last_day, active";

    private static final RowMapper<Coupon> COUPONS = row -> Coupon.reconstitute(row.getString("code"),
            row.getInt("percent_off"), row.getObject("last_day", LocalDate.class), row.getBoolean("active"));

    private final JdbcExecutor jdbc;

    /**
     * Creates the repository.
     *
     * @param jdbc runs the SQL
     */
    @Inject
    public JdbcCouponRepository(JdbcExecutor jdbc) {
        this.jdbc = jdbc;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected JdbcCouponRepository() {
        this(null);
    }

    @Override
    public Coupon add(Coupon coupon) {
        try {
            jdbc.update("INSERT INTO coupons (code, percent_off, last_day, active) VALUES (?, ?, ?, ?)",
                    coupon.code(), coupon.percent(), coupon.lastDay(), coupon.isActive());
        } catch (DataAccessException e) {
            // The code is the table's only unique key. A plain name check is not enough: when two inserts
            // collide at the same moment, H2 reports its internal index name instead of pk_coupons.
            if (e.violates("pk_coupons") || e.isUniqueViolation()) {
                throw Coupon.codeTaken(coupon.code());
            }
            throw e;
        }
        return coupon;
    }

    @Override
    public Coupon update(Coupon coupon) {
        int updated = jdbc.update("UPDATE coupons SET percent_off = ?, last_day = ?, active = ? WHERE code = ?",
                coupon.percent(), coupon.lastDay(), coupon.isActive(), coupon.code());
        if (updated == 0) {
            throw new NotFoundException("Coupon", coupon.code());
        }
        return coupon;
    }

    @Override
    public Optional<Coupon> findByCode(String code) {
        return jdbc.query("SELECT " + COLUMNS + " FROM coupons WHERE code = ?", COUPONS, code).stream().findFirst();
    }

    @Override
    public List<Coupon> findAll() {
        return jdbc.query("SELECT " + COLUMNS + " FROM coupons ORDER BY last_day DESC, code", COUPONS);
    }
}

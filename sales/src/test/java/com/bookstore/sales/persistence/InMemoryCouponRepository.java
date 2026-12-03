package com.bookstore.sales.persistence;

import com.bookstore.sales.domain.Coupon;
import com.bookstore.sales.domain.CouponRepository;
import com.bookstore.shared.kernel.error.NotFoundException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Coupons in a map keyed by code; every read returns a fresh copy, like the database. */
public class InMemoryCouponRepository implements CouponRepository {

    private final Map<String, Coupon> coupons = new ConcurrentHashMap<>();

    @Override
    public Coupon add(Coupon coupon) {
        if (coupons.putIfAbsent(coupon.code(), copyOf(coupon)) != null) {
            throw Coupon.codeTaken(coupon.code());
        }
        return coupon;
    }

    @Override
    public Coupon update(Coupon coupon) {
        if (coupons.replace(coupon.code(), copyOf(coupon)) == null) {
            throw new NotFoundException("Coupon", coupon.code());
        }
        return coupon;
    }

    @Override
    public Optional<Coupon> findByCode(String code) {
        return Optional.ofNullable(coupons.get(code)).map(InMemoryCouponRepository::copyOf);
    }

    @Override
    public List<Coupon> findAll() {
        return coupons.values().stream()
                .sorted(Comparator.comparing(Coupon::lastDay).reversed().thenComparing(Coupon::code))
                .map(InMemoryCouponRepository::copyOf)
                .toList();
    }

    private static Coupon copyOf(Coupon coupon) {
        return Coupon.reconstitute(coupon.code(), coupon.percent(), coupon.lastDay(), coupon.isActive());
    }
}

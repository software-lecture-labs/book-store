package com.bookstore.sales.persistence;

import com.bookstore.sales.domain.CouponAttempts;
import com.bookstore.shared.kernel.identity.CustomerId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Coupon attempts in a list, for tests without a database. */
public class InMemoryCouponAttempts implements CouponAttempts {

    private record Attempt(CustomerId customerId, Instant at) {
    }

    private final List<Attempt> attempts = new ArrayList<>();

    @Override
    public synchronized void record(CustomerId customerId, Instant at) {
        attempts.add(new Attempt(customerId, at));
    }

    @Override
    public synchronized int countSince(CustomerId customerId, Instant since) {
        return (int) attempts.stream()
                .filter(attempt -> attempt.customerId().equals(customerId) && !attempt.at().isBefore(since))
                .count();
    }

    @Override
    public synchronized void forgetBefore(Instant before) {
        attempts.removeIf(attempt -> attempt.at().isBefore(before));
    }
}

package com.bookstore.customer.persistence;

import com.bookstore.customer.domain.PasswordReset;
import com.bookstore.customer.domain.PasswordResetRepository;
import com.bookstore.shared.kernel.identity.CustomerId;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Password resets in a map keyed by the token hash; a lookup returns a fresh copy, like the database. */
public class InMemoryPasswordResetRepository implements PasswordResetRepository {

    private final Map<String, PasswordReset> resets = new ConcurrentHashMap<>();

    @Override
    public void add(PasswordReset reset) {
        resets.put(reset.tokenHash(), reset);
    }

    @Override
    public Optional<PasswordReset> findByTokenHash(String tokenHash) {
        return Optional.ofNullable(resets.get(tokenHash))
                .map(r -> PasswordReset.reconstitute(r.tokenHash(), r.customerId(), r.expiresAt()));
    }

    @Override
    public boolean remove(String tokenHash) {
        return resets.remove(tokenHash) != null;
    }

    @Override
    public int countFor(CustomerId customerId) {
        return (int) resets.values().stream().filter(reset -> reset.customerId().equals(customerId)).count();
    }

    @Override
    public void removeExpired(Instant now) {
        resets.values().removeIf(reset -> !reset.expiresAt().isAfter(now));
    }

    @Override
    public void removeAllFor(CustomerId customerId) {
        resets.values().removeIf(reset -> reset.customerId().equals(customerId));
    }
}

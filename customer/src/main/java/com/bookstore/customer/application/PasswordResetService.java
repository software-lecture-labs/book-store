package com.bookstore.customer.application;

import com.bookstore.customer.api.PasswordResetFacade;
import com.bookstore.customer.domain.Customer;
import com.bookstore.customer.domain.CustomerRepository;
import com.bookstore.customer.domain.Email;
import com.bookstore.customer.domain.PasswordHasher;
import com.bookstore.customer.domain.PasswordPolicy;
import com.bookstore.customer.domain.PasswordReset;
import com.bookstore.customer.domain.PasswordResetRepository;
import com.bookstore.customer.domain.PasswordResetRequested;
import com.bookstore.shared.kernel.error.ValidationException;
import com.bookstore.shared.kernel.event.Notifier;
import com.bookstore.shared.kernel.transaction.TransactionRunner;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Resets forgotten passwords with one-time links (ACC-9).
 */
@ApplicationScoped
public class PasswordResetService implements PasswordResetFacade {

    /** The page the link opens; the token follows in the query string. */
    public static final String RESET_PAGE = "reset-password.html?token=";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final CustomerRepository customers;
    private final PasswordResetRepository resets;
    private final PasswordHasher passwordHasher;
    private final Notifier notifier;
    private final TransactionRunner transactions;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param customers      where customers are stored
     * @param resets         where resets are stored
     * @param passwordHasher hashes the new password
     * @param notifier       tells the customer the link
     * @param transactions   runs work in a transaction
     * @param clock          the clock giving the current time
     */
    @Inject
    public PasswordResetService(CustomerRepository customers, PasswordResetRepository resets,
                                PasswordHasher passwordHasher, Notifier notifier, TransactionRunner transactions,
                                Clock clock) {
        this.customers = customers;
        this.resets = resets;
        this.passwordHasher = passwordHasher;
        this.notifier = notifier;
        this.transactions = transactions;
        this.clock = clock;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected PasswordResetService() {
        this(null, null, null, null, null, null);
    }

    @Override
    public void requestReset(String email) {
        Optional<Customer> customer = parse(email).flatMap(customers::findByEmail).filter(Customer::isActive);
        if (customer.isEmpty()) {
            return;
        }
        String token = newToken();
        PasswordReset reset = PasswordReset.issue(customer.get().id(), token, clock);
        transactions.run(() -> resets.add(reset));
        notifier.publish(new PasswordResetRequested(reset.customerId(), customer.get().email().value(),
                RESET_PAGE + token, reset.expiresAt(), Instant.now(clock)));
    }

    @Override
    public void resetPassword(String token, String newPassword) {
        PasswordPolicy.check(newPassword);
        String tokenHash = token == null || token.isBlank() ? null : PasswordReset.hashOf(token);
        transactions.run(() -> {
            PasswordReset reset = Optional.ofNullable(tokenHash).flatMap(resets::findByTokenHash)
                    .orElseThrow(PasswordReset::invalid);
            reset.use(clock);
            Customer customer = customers.findById(reset.customerId()).filter(Customer::isActive)
                    .orElseThrow(PasswordReset::invalid);
            customer.changePasswordHash(passwordHasher.hash(newPassword));
            customers.save(customer);
            resets.removeAllFor(customer.id());
        });
    }

    private static Optional<Email> parse(String email) {
        try {
            return Optional.of(Email.of(email));
        } catch (ValidationException e) {
            return Optional.empty();
        }
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}

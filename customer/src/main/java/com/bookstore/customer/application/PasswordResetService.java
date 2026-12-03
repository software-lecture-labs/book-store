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
import com.bookstore.shared.kernel.task.BackgroundTasks;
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
 *
 * <p>Asking for a link answers the same way, and about as fast, whether or not the address belongs to
 * an account: the request looks nothing up and hands the work to {@link BackgroundTasks}, which looks
 * the address up, stores the reset and sends the link. There it also removes expired resets and sends
 * no new link to a customer who already has {@link PasswordReset#MAX_OPEN} open ones.
 */
@ApplicationScoped
public class PasswordResetService implements PasswordResetFacade {

    /**
     * The page the link opens; the token follows in the fragment, which browsers never send to a
     * server, not even in the {@code Referer} header of a later request.
     */
    public static final String RESET_PAGE = "reset-password.html#token=";

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final System.Logger LOG = System.getLogger(PasswordResetService.class.getName());

    private final CustomerRepository customers;
    private final PasswordResetRepository resets;
    private final PasswordHasher passwordHasher;
    private final Notifier notifier;
    private final TransactionRunner transactions;
    private final BackgroundTasks background;
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param customers      where customers are stored
     * @param resets         where resets are stored
     * @param passwordHasher hashes the new password
     * @param notifier       tells the customer the link
     * @param transactions   runs work in a transaction
     * @param background     runs the handling of a request for a link after it was answered
     * @param clock          the clock giving the current time
     */
    @Inject
    public PasswordResetService(CustomerRepository customers, PasswordResetRepository resets,
                                PasswordHasher passwordHasher, Notifier notifier, TransactionRunner transactions,
                                BackgroundTasks background, Clock clock) {
        this.customers = customers;
        this.resets = resets;
        this.passwordHasher = passwordHasher;
        this.notifier = notifier;
        this.transactions = transactions;
        this.background = background;
        this.clock = clock;
    }

    /** For the CDI container's client proxy only; never called by the application. */
    protected PasswordResetService() {
        this(null, null, null, null, null, null, null);
    }

    @Override
    public void requestReset(String email) {
        background.submit(() -> {
            try {
                issueFor(email);
            } catch (RuntimeException e) {
                LOG.log(System.Logger.Level.WARNING, "A password reset link could not be sent", e);
            }
        });
    }

    private void issueFor(String email) {
        Optional<Customer> customer = parse(email).flatMap(customers::findByEmail).filter(Customer::isActive);
        if (customer.isEmpty()) {
            return;
        }
        String token = newToken();
        PasswordReset reset = PasswordReset.issue(customer.get().id(), token, clock);
        boolean issued = transactions.inTransaction(() -> {
            resets.removeExpired(Instant.now(clock));
            if (resets.countFor(reset.customerId()) >= PasswordReset.MAX_OPEN) {
                return false;
            }
            resets.add(reset);
            return true;
        });
        if (!issued) {
            LOG.log(System.Logger.Level.INFO, "Customer {0} already has {1} open password resets; no new link sent",
                    reset.customerId(), PasswordReset.MAX_OPEN);
            return;
        }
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
            reset.requireUnexpired(clock);
            // Removing the row is what uses the link: a second request with the same token waits for
            // this transaction and then removes nothing.
            if (!resets.remove(reset.tokenHash())) {
                throw PasswordReset.invalid();
            }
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

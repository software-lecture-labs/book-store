package com.bookstore.customer.domain;

import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.identity.CustomerId;
import com.bookstore.shared.kernel.validation.Guard;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/**
 * A one-time permission to choose a new password without knowing the old one, for a customer who
 * forgot it (ACC-9).
 *
 * <p>The customer receives a random token; only its SHA-256 hash is stored, so a copy of the
 * database cannot be used to take over accounts. A reset is valid for {@link #VALIDITY} and can be
 * used once: the stored row is the permission, and using it removes the row in the same transaction
 * that changes the password ({@link PasswordResetRepository#remove}), so of two requests with the same
 * token only one can win. A customer has at most {@link #MAX_OPEN} unexpired resets at a time.
 */
public final class PasswordReset {

    /** How long a reset link can be used. */
    public static final Duration VALIDITY = Duration.ofMinutes(30);

    /** How many unexpired resets a customer may have; further requests send no new link. */
    public static final int MAX_OPEN = 3;

    /** Error code for an unknown, expired or already used reset link. */
    public static final String INVALID = "password-reset.invalid";

    private final String tokenHash;
    private final CustomerId customerId;
    private final Instant expiresAt;

    private PasswordReset(String tokenHash, CustomerId customerId, Instant expiresAt) {
        this.tokenHash = Guard.requireText(tokenHash, "tokenHash", 64);
        this.customerId = Guard.requireNonNull(customerId, "customerId");
        this.expiresAt = Guard.requireNonNull(expiresAt, "expiresAt");
    }

    /**
     * Issues a reset for a customer.
     *
     * @param customerId the customer who asked for it
     * @param token      the random token the customer will receive
     * @param clock      the clock giving the issue time
     * @return the reset, not yet stored
     */
    public static PasswordReset issue(CustomerId customerId, String token, Clock clock) {
        return new PasswordReset(hashOf(token), customerId, Instant.now(clock).plus(VALIDITY));
    }

    /**
     * Reconstitutes a reset loaded from storage.
     *
     * @param tokenHash  the stored hash of the token
     * @param customerId the customer
     * @param expiresAt  when it stops being valid
     * @return the reset
     */
    public static PasswordReset reconstitute(String tokenHash, CustomerId customerId, Instant expiresAt) {
        return new PasswordReset(tokenHash, customerId, expiresAt);
    }

    /**
     * Returns the stored form of a token.
     *
     * @param token the token as the customer received it
     * @return its SHA-256 hash, 64 hexadecimal digits
     */
    public static String hashOf(String token) {
        Guard.requireText(token, "token", 200);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java platform has SHA-256", e);
        }
    }

    /**
     * Checks that the reset can still be used to choose a new password. Whether it was used already
     * is the repository's to say: a used reset is no longer stored.
     *
     * @param clock the clock giving the current time
     * @throws RuleViolationException if it has expired
     */
    public void requireUnexpired(Clock clock) {
        if (!Instant.now(clock).isBefore(expiresAt)) {
            throw invalid();
        }
    }

    /** @return the error for a reset link that cannot be used */
    public static RuleViolationException invalid() {
        return new RuleViolationException(INVALID, "The password reset link is unknown, expired or already used");
    }

    /** @return the hash of the token */
    public String tokenHash() {
        return tokenHash;
    }

    /** @return the customer who may choose a new password */
    public CustomerId customerId() {
        return customerId;
    }

    /** @return when the reset stops being valid */
    public Instant expiresAt() {
        return expiresAt;
    }
}

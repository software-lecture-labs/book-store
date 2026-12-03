package com.bookstore.shared.kernel.error;

/**
 * Signals that a caller tried something too often in a short time and has to wait, for example
 * guessing discount codes. Its kind is {@link Kind#TOO_MANY_ATTEMPTS}.
 */
public class TooManyAttemptsException extends DomainException {

    /**
     * Creates an exception with a specific error code.
     *
     * @param code    stable machine-readable code, for example {@code "coupon.too-many-attempts"}
     * @param message human-readable description for logs
     */
    public TooManyAttemptsException(String code, String message) {
        super(Kind.TOO_MANY_ATTEMPTS, code, message);
    }
}

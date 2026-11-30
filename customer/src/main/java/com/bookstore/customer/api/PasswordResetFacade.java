package com.bookstore.customer.api;

import com.bookstore.shared.kernel.error.RuleViolationException;
import com.bookstore.shared.kernel.error.ValidationException;

/**
 * Choosing a new password after forgetting the old one (ACC-9). Both steps are open to visitors.
 */
public interface PasswordResetFacade {

    /**
     * Sends a customer a one-time link for choosing a new password. Nothing tells the caller whether
     * the address is registered, so the form cannot be used to find out who is a customer.
     *
     * @param email the e-mail address as typed
     */
    void requestReset(String email);

    /**
     * Sets a new password with the token from the link.
     *
     * @param token       the token from the link
     * @param newPassword the new password
     * @throws ValidationException    if the new password breaks a rule
     * @throws RuleViolationException if the link is unknown, expired or already used
     */
    void resetPassword(String token, String newPassword);
}

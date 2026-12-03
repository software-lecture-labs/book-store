package com.bookstore.customer.domain;

import com.bookstore.shared.kernel.event.DomainEvent;
import com.bookstore.shared.kernel.identity.CustomerId;

import java.time.Instant;

/**
 * A customer asked to reset a forgotten password; the notifier tells them the link (ACC-9). Like the
 * order notifications, no e-mail is sent yet: the link is written to the server log.
 *
 * @param customerId the customer
 * @param email      where the link would be sent
 * @param link       the page that lets the customer choose a new password, with the token
 * @param expiresAt  when the link stops working
 * @param occurredAt when the customer asked
 */
public record PasswordResetRequested(CustomerId customerId, String email, String link, Instant expiresAt,
                                     Instant occurredAt) implements DomainEvent {
}

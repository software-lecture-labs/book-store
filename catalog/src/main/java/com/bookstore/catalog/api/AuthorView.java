package com.bookstore.catalog.api;

/**
 * An author, as the administrator manages them (ADM-2).
 *
 * @param id      the author's id
 * @param name    the name
 * @param version the stored version, for {@code If-Match} (ADR-0022)
 */
public record AuthorView(long id, String name, int version) {
}

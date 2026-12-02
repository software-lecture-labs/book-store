package com.bookstore.catalog.api;

import java.util.List;

/**
 * One category in the navigation tree, with its subcategories.
 *
 * @param id       the category's id
 * @param name     the name
 * @param children the subcategories, by name
 * @param version  the stored version, for {@code If-Match} (ADR-0022)
 */
public record CategoryNode(long id, String name, List<CategoryNode> children, int version) {

    /** Copies the children. */
    public CategoryNode {
        children = List.copyOf(children);
    }
}

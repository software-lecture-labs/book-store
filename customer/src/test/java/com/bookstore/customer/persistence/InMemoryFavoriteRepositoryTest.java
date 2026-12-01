package com.bookstore.customer.persistence;

/** The favorite repository contract on the in-memory implementation. */
class InMemoryFavoriteRepositoryTest extends FavoriteRepositoryContract {

    @Override
    protected CustomerDb newDb() {
        return CustomerDb.inMemory();
    }
}

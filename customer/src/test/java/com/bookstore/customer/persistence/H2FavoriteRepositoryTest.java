package com.bookstore.customer.persistence;

/** The favorite repository contract on the JDBC implementation and H2 in PostgreSQL mode. */
class H2FavoriteRepositoryTest extends FavoriteRepositoryContract {

    @Override
    protected CustomerDb newDb() {
        return new CustomerDb();
    }
}

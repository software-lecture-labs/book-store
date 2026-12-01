package com.bookstore.customer.application;

import com.bookstore.shared.jdbc.TestDatabase;

/** The favorite race on H2 in PostgreSQL mode. */
class H2FavoriteRaceTest extends FavoriteRaceContract {

    @Override
    protected TestDatabase newDatabase() {
        return TestDatabase.withModules("customer");
    }
}

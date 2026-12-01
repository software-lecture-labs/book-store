package com.bookstore.customer.application;

import com.bookstore.shared.jdbc.EnabledIfDocker;
import com.bookstore.shared.jdbc.PostgresTestDatabase;
import com.bookstore.shared.jdbc.TestDatabase;

/** The favorite race on PostgreSQL 17, when Docker is available. */
@EnabledIfDocker
class PostgresFavoriteRaceTest extends FavoriteRaceContract {

    @Override
    protected TestDatabase newDatabase() {
        return PostgresTestDatabase.withModules("customer");
    }
}

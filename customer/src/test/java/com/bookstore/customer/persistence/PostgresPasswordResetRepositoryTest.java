package com.bookstore.customer.persistence;

import com.bookstore.shared.jdbc.EnabledIfDocker;
import com.bookstore.shared.jdbc.PostgresTestDatabase;

/** The password reset repository contract on the JDBC implementation and PostgreSQL 17, when Docker is available. */
@EnabledIfDocker
class PostgresPasswordResetRepositoryTest extends PasswordResetRepositoryContract {

    @Override
    protected CustomerDb newDb() {
        return new CustomerDb(PostgresTestDatabase.withModules("customer"));
    }
}

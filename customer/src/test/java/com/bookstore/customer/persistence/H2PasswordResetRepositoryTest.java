package com.bookstore.customer.persistence;

/** The password reset repository contract on the JDBC implementation and H2 in PostgreSQL mode. */
class H2PasswordResetRepositoryTest extends PasswordResetRepositoryContract {

    @Override
    protected CustomerDb newDb() {
        return new CustomerDb();
    }
}

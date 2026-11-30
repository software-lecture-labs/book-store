package com.bookstore.customer.persistence;

/** The password reset repository contract on the in-memory implementation. */
class InMemoryPasswordResetRepositoryTest extends PasswordResetRepositoryContract {

    @Override
    protected CustomerDb newDb() {
        return CustomerDb.inMemory();
    }
}

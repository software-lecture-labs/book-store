-- Book Store schema: customer module, version 4 (ACC-9).
--
-- One-time links for choosing a new password after forgetting the old one. Only the SHA-256 hash of
-- the token is stored; a row is removed when the customer uses one of their links.
-- (Version 2 and 3 are taken by the favourites and the page preferences changes.)

CREATE TABLE password_resets (
    token_hash CHAR(64)     PRIMARY KEY,
    user_id    BIGINT       NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_password_resets_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_password_resets_user ON password_resets (user_id);

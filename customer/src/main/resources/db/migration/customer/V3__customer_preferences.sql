-- Book Store schema: customer module, version 3 (ACC-8).
--
-- The language and colour theme a customer chose are kept with the account, so they follow the
-- customer to another device. Existing accounts get the defaults: Turkish and the device's theme.
-- As in version 1, the allowed codes live in reference tables behind foreign keys.

CREATE TABLE page_languages (
    code VARCHAR(10) PRIMARY KEY
);

INSERT INTO page_languages (code) VALUES ('TR'), ('EN');

CREATE TABLE page_themes (
    code VARCHAR(10) PRIMARY KEY
);

INSERT INTO page_themes (code) VALUES ('SYSTEM'), ('LIGHT'), ('DARK');

ALTER TABLE users ADD COLUMN preferred_language VARCHAR(10) NOT NULL DEFAULT 'TR';
ALTER TABLE users ADD COLUMN preferred_theme VARCHAR(10) NOT NULL DEFAULT 'SYSTEM';
ALTER TABLE users ADD CONSTRAINT fk_users_language FOREIGN KEY (preferred_language) REFERENCES page_languages (code);
ALTER TABLE users ADD CONSTRAINT fk_users_theme FOREIGN KEY (preferred_theme) REFERENCES page_themes (code);

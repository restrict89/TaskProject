-- Assumes the users table is empty, so NOT NULL can be applied immediately.
ALTER TABLE users
    ADD COLUMN password_hash VARCHAR(255) NOT NULL;

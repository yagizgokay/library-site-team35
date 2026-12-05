-- LIB-38: members and librarians sign in with a password; only its BCrypt hash is stored.
-- NULL means the account has no password yet and cannot sign in.
-- V4 is used by LIB-33 (loan returns).

ALTER TABLE members ADD COLUMN password_hash VARCHAR(100);

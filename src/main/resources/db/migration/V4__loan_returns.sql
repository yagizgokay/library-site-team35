-- LIB-33: a loan can be returned; the moment of return is stored.
-- Portable SQL: runs on H2 (dev/test) and PostgreSQL 16 (Docker).

ALTER TABLE loans ADD COLUMN returned_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE loans DROP CONSTRAINT ck_loans_status;
ALTER TABLE loans ADD CONSTRAINT ck_loans_status CHECK (status IN ('ACTIVE', 'RETURNED'));

-- A returned loan always has its moment of return; an active one never has.
ALTER TABLE loans ADD CONSTRAINT ck_loans_returned_at
    CHECK ((status = 'ACTIVE' AND returned_at IS NULL) OR (status = 'RETURNED' AND returned_at IS NOT NULL));

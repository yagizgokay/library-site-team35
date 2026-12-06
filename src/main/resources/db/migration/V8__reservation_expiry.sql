-- LIB-37: a hold not collected by its deadline expires (BR-15); the reservation is kept as EXPIRED with its copy and deadline.
-- Portable SQL: runs on H2 (dev/test) and PostgreSQL 16 (Docker).

ALTER TABLE reservations DROP CONSTRAINT ck_reservations_status;
ALTER TABLE reservations ADD CONSTRAINT ck_reservations_status
    CHECK (status IN ('WAITING', 'READY', 'FULFILLED', 'EXPIRED'));

ALTER TABLE reservations DROP CONSTRAINT ck_reservations_hold;
ALTER TABLE reservations ADD CONSTRAINT ck_reservations_hold
    CHECK ((status = 'WAITING' AND copy_id IS NULL AND hold_until IS NULL)
        OR (status IN ('READY', 'FULFILLED', 'EXPIRED') AND copy_id IS NOT NULL AND hold_until IS NOT NULL));

CREATE INDEX ix_reservations_status_hold_until ON reservations (status, hold_until);

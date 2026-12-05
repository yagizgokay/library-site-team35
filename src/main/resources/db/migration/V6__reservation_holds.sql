-- LIB-34: a returned copy is set aside for a reservation until the hold deadline; collecting it fulfils the reservation.
-- Portable SQL: runs on H2 (dev/test) and PostgreSQL 16 (Docker).
-- V5 is taken by LIB-38 (member passwords, PR #18).

ALTER TABLE reservations ADD COLUMN copy_id BIGINT;
ALTER TABLE reservations ADD COLUMN hold_until TIMESTAMP WITH TIME ZONE;
ALTER TABLE reservations ADD CONSTRAINT fk_reservations_copy FOREIGN KEY (copy_id) REFERENCES copies (id);

ALTER TABLE reservations DROP CONSTRAINT ck_reservations_status;
ALTER TABLE reservations ADD CONSTRAINT ck_reservations_status CHECK (status IN ('WAITING', 'READY', 'FULFILLED'));

-- A waiting reservation holds no copy; a ready or fulfilled one always has its copy and deadline.
ALTER TABLE reservations ADD CONSTRAINT ck_reservations_hold
    CHECK ((status = 'WAITING' AND copy_id IS NULL AND hold_until IS NULL)
        OR (status IN ('READY', 'FULFILLED') AND copy_id IS NOT NULL AND hold_until IS NOT NULL));

CREATE INDEX ix_reservations_copy ON reservations (copy_id);

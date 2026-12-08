-- LIB-36: a member or a librarian cancels an open reservation (BR-16). A cancelled READY reservation keeps its copy and
-- deadline as a record, like an EXPIRED one; a cancelled WAITING reservation never had them.
-- Portable SQL: runs on H2 (dev/test) and PostgreSQL 16 (Docker).

ALTER TABLE reservations DROP CONSTRAINT ck_reservations_status;
ALTER TABLE reservations ADD CONSTRAINT ck_reservations_status
    CHECK (status IN ('WAITING', 'READY', 'FULFILLED', 'EXPIRED', 'CANCELLED'));

ALTER TABLE reservations DROP CONSTRAINT ck_reservations_hold;
ALTER TABLE reservations ADD CONSTRAINT ck_reservations_hold
    CHECK ((status = 'WAITING' AND copy_id IS NULL AND hold_until IS NULL)
        OR (status IN ('READY', 'FULFILLED', 'EXPIRED') AND copy_id IS NOT NULL AND hold_until IS NOT NULL)
        OR (status = 'CANCELLED' AND ((copy_id IS NULL AND hold_until IS NULL)
                                   OR (copy_id IS NOT NULL AND hold_until IS NOT NULL))));

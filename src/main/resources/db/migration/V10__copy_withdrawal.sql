-- LIB-40: a withdrawn copy keeps why and when it was withdrawn (BR-17, SR-16); a reservation cancelled because its
-- title was withdrawn keeps that reason (BR-18). Additive: nullable columns only.
-- Portable SQL: runs on H2 (dev/test) and PostgreSQL 16 (Docker).

ALTER TABLE copies ADD COLUMN withdrawal_reason VARCHAR(16);
ALTER TABLE copies ADD COLUMN withdrawn_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE copies ADD CONSTRAINT ck_copies_withdrawal_reason
    CHECK (withdrawal_reason IS NULL OR withdrawal_reason IN ('LOST', 'DAMAGED', 'OUTDATED', 'OTHER'));

ALTER TABLE reservations ADD COLUMN cancel_reason VARCHAR(64);

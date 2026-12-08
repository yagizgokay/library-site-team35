-- LIB-63: a librarian clears a fine after payment at the desk (UR-07, SR-18, S1-Q11). The fine keeps when it was
-- cleared and by which librarian. Payment itself is never recorded in the system.
-- Portable SQL: runs on H2 (dev/test) and PostgreSQL 16 (Docker).

ALTER TABLE fines ADD COLUMN cleared_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE fines ADD COLUMN cleared_by_id BIGINT;
ALTER TABLE fines ADD CONSTRAINT fk_fines_cleared_by FOREIGN KEY (cleared_by_id) REFERENCES members (id);

ALTER TABLE fines DROP CONSTRAINT ck_fines_status;
ALTER TABLE fines ADD CONSTRAINT ck_fines_status CHECK (status IN ('UNPAID', 'CLEARED'));
-- A cleared fine always says when and by whom; an unpaid fine has neither.
ALTER TABLE fines ADD CONSTRAINT ck_fines_cleared CHECK (
    (status = 'UNPAID' AND cleared_at IS NULL AND cleared_by_id IS NULL)
    OR (status = 'CLEARED' AND cleared_at IS NOT NULL AND cleared_by_id IS NOT NULL));

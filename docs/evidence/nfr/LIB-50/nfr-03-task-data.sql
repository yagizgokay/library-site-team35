-- LIB-50, NFR-03: synthetic starting state for the five task cards of nfr-03-usability-test-plan.md.
-- Run once on a fresh Docker Compose test database after the app has started with the seed data:
--   docker compose exec -T db psql -U library -d library -v ON_ERROR_STOP=1 < docs/evidence/nfr/LIB-50/nfr-03-task-data.sql
-- Dates are relative to the moment it is run (Europe/Istanbul), so run it on the day of the session.
--
--   T1 lend:     SEED-0002 stays AVAILABLE; graduate1 has no loans, reservations or fines.
--   T2 return:   SEED-0005 is lent to academic1, due in 28 days (no fine on return).
--   T3 cancel:   academic2 has a READY reservation of "Synthetic Algorithms" with SEED-0007 on the hold shelf.
--   T4 withdraw: SEED-0009 stays AVAILABLE.
--   T5 clear:    staff1 has an UNPAID fine of 25.00 TL for SEED-0010, returned 4 days ago, 7 days late
--                (ADMINISTRATIVE tariff: 5 TL a day after 2 grace days, application.yml).
-- Copies and members of session-2-demo-data.sql are not used, but both files expect a fresh database.
BEGIN;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM loans) OR EXISTS (SELECT 1 FROM reservations) OR EXISTS (SELECT 1 FROM fines) THEN
        RAISE EXCEPTION 'Loans, reservations or fines already exist: start from a fresh test database';
    END IF;
END $$;

-- T2: an active loan that is not overdue. Due dates are stored as 23:59:59 library time (LoanPeriodPolicy).
INSERT INTO loans (copy_id, member_id, loaned_at, due_at, status)
SELECT c.id, m.id,
       now() - INTERVAL '2 days',
       (((now() AT TIME ZONE 'Europe/Istanbul')::date + 28) + TIME '23:59:59') AT TIME ZONE 'Europe/Istanbul',
       'ACTIVE'
FROM copies c, members m
WHERE c.barcode = 'SEED-0005' AND c.state = 'AVAILABLE' AND m.username = 'academic1';
UPDATE copies SET state = 'LOANED' WHERE barcode = 'SEED-0005';

-- T3: a reservation whose copy was set aside yesterday; the hold runs until the end of the day after tomorrow
-- (3 hold days, application.yml).
INSERT INTO reservations (item_id, member_id, reserved_at, status, copy_id, hold_until)
SELECT c.item_id, m.id,
       now() - INTERVAL '5 days',
       'READY',
       c.id,
       (((now() AT TIME ZONE 'Europe/Istanbul')::date + 2) + TIME '23:59:59') AT TIME ZONE 'Europe/Istanbul'
FROM copies c, members m
WHERE c.barcode = 'SEED-0007' AND c.state = 'AVAILABLE' AND m.username = 'academic2';
UPDATE copies SET state = 'RESERVED' WHERE barcode = 'SEED-0007';

-- T5: a returned loan that was 7 days late, and its unpaid fine: (7 - 2 grace days) x 5 TL = 25.00 TL.
INSERT INTO loans (copy_id, member_id, loaned_at, due_at, status, returned_at)
SELECT c.id, m.id,
       now() - INTERVAL '25 days',
       (((now() AT TIME ZONE 'Europe/Istanbul')::date - 11) + TIME '23:59:59') AT TIME ZONE 'Europe/Istanbul',
       'RETURNED',
       now() - INTERVAL '4 days'
FROM copies c, members m
WHERE c.barcode = 'SEED-0010' AND c.state = 'AVAILABLE' AND m.username = 'staff1';

INSERT INTO fines (loan_id, member_id, amount, status, created_at)
SELECT l.id, l.member_id, 25.00, 'UNPAID', l.returned_at
FROM loans l JOIN copies c ON c.id = l.copy_id
WHERE c.barcode = 'SEED-0010';

DO $$
BEGIN
    IF (SELECT count(*) FROM loans WHERE status = 'ACTIVE') <> 1
       OR (SELECT count(*) FROM reservations WHERE status = 'READY') <> 1
       OR (SELECT count(*) FROM fines WHERE status = 'UNPAID') <> 1
       OR (SELECT count(*) FROM copies WHERE barcode IN ('SEED-0002', 'SEED-0009') AND state = 'AVAILABLE') <> 2 THEN
        RAISE EXCEPTION 'The NFR-03 task data did not load as expected';
    END IF;
END $$;

COMMIT;

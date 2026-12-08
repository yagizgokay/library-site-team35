-- LIB-56 client session 2: synthetic loans for the prototype tasks of session-2-guide.md.
-- Run once on the Docker Compose test database after the app has started with the seed data:
--   docker compose exec -T db psql -U library -d library -v ON_ERROR_STOP=1 < docs/requirements/client-sessions/session-2-demo-data.sql
-- Dates are relative to the day it is run (Europe/Istanbul), so run it on the day of the session.
--
--   student1 (UNDERGRADUATE): 3 loans due in 12 days -> at the limit for S2-T03 (lend SEED-0002 to student1),
--                             and loans with due dates for S2-T08.
--   student2 (UNDERGRADUATE): 1 loan of SEED-0011 that was due 6 days ago -> S2-T05 (record its return, a fine
--                             is calculated), then S2-T09 (sign in as student2 and see the fine).
-- All other seed copies stay AVAILABLE, for S2-T01, S2-T04 and S2-T06.
BEGIN;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM loans l JOIN copies c ON c.id = l.copy_id
               WHERE c.barcode IN ('SEED-0001', 'SEED-0004', 'SEED-0006', 'SEED-0011')) THEN
        RAISE EXCEPTION 'Demo loans already exist: start from a fresh test database';
    END IF;
END $$;

-- The end of a day in library time, as stored by LoanPeriodPolicy (23:59:59 Europe/Istanbul).
CREATE TEMP TABLE demo_loans (barcode TEXT, username TEXT, loaned_at TIMESTAMPTZ, due_at TIMESTAMPTZ) ON COMMIT DROP;
INSERT INTO demo_loans
SELECT b, 'student1',
       now() - INTERVAL '2 days',
       (((now() AT TIME ZONE 'Europe/Istanbul')::date + 12) + TIME '23:59:59') AT TIME ZONE 'Europe/Istanbul'
FROM unnest(ARRAY['SEED-0001', 'SEED-0004', 'SEED-0006']) AS b
UNION ALL
SELECT 'SEED-0011', 'student2',
       now() - INTERVAL '20 days',
       (((now() AT TIME ZONE 'Europe/Istanbul')::date - 6) + TIME '23:59:59') AT TIME ZONE 'Europe/Istanbul';

INSERT INTO loans (copy_id, member_id, loaned_at, due_at, status)
SELECT c.id, m.id, d.loaned_at, d.due_at, 'ACTIVE'
FROM demo_loans d
JOIN copies c ON c.barcode = d.barcode AND c.state = 'AVAILABLE'
JOIN members m ON m.username = d.username;

UPDATE copies SET state = 'LOANED'
WHERE barcode IN (SELECT barcode FROM demo_loans);

DO $$
BEGIN
    IF (SELECT count(*) FROM loans WHERE status = 'ACTIVE') <> 4 THEN
        RAISE EXCEPTION 'Expected 4 active loans after loading the demo data';
    END IF;
END $$;

COMMIT;

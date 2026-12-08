-- LIB-53 initial NFR check: synthetic reference data set of S1-Q32 on top of the seed data.
-- Targets: 5,000 titles, 12,000 copies, 2,000 active members, 3,000 active loans, 500 waiting reservations.
BEGIN;
INSERT INTO items (isbn, title, author)
SELECT 'REF-' || lpad(n::text, 5, '0'), 'Synthetic Reference Title ' || n, 'Synthetic Author ' || (n % 700)
FROM generate_series(1, 5000 - (SELECT count(*) FROM items)) AS n;

INSERT INTO copies (item_id, barcode, state)
SELECT i.id, 'REF-C' || lpad(n::text, 5, '0'), 'AVAILABLE'
FROM generate_series(1, 12000 - (SELECT count(*) FROM copies)) AS n
JOIN (SELECT id, row_number() OVER (ORDER BY id) AS rn FROM items WHERE isbn LIKE 'REF-%') i
  ON i.rn = 1 + (n - 1) % (SELECT count(*) FROM items WHERE isbn LIKE 'REF-%');

INSERT INTO members (username, full_name, category, role, active, password_hash)
SELECT 'ref.m' || lpad(n::text, 4, '0'), 'Synthetic Member ' || n,
       (ARRAY['UNDERGRADUATE','GRADUATE','ACADEMIC','ADMINISTRATIVE'])[1 + n % 4], 'MEMBER', TRUE,
       (SELECT password_hash FROM members WHERE username = 'student1')
FROM generate_series(1, 2000 - (SELECT count(*) FROM members WHERE role = 'MEMBER' AND active)) AS n;

-- 3,000 active loans, not overdue: all copies of the first reference titles, members ref.m0001.. (1 or 2 loans each).
WITH c AS (SELECT id, row_number() OVER (ORDER BY item_id, id) AS rn FROM copies WHERE barcode LIKE 'REF-C%' ORDER BY item_id, id LIMIT 3000),
     m AS (SELECT id, row_number() OVER (ORDER BY id) AS rn, count(*) OVER () AS total FROM members WHERE username LIKE 'ref.m%')
INSERT INTO loans (copy_id, member_id, loaned_at, due_at, status)
SELECT c.id, m.id, now() - interval '5 days', now() + interval '9 days', 'ACTIVE'
FROM c JOIN m ON m.rn = 1 + (c.rn - 1) % m.total;
UPDATE copies SET state = 'LOANED' WHERE id IN (SELECT copy_id FROM loans WHERE status = 'ACTIVE');

-- 500 waiting reservations on titles whose copies are all on loan (BR-12), one per member.
WITH t AS (SELECT i.id, row_number() OVER (ORDER BY i.id) AS rn FROM items i
           WHERE i.isbn LIKE 'REF-%' AND NOT EXISTS (SELECT 1 FROM copies c WHERE c.item_id = i.id AND c.state = 'AVAILABLE')),
     m AS (SELECT id, row_number() OVER (ORDER BY id DESC) AS rn FROM members WHERE username LIKE 'ref.m%')
INSERT INTO reservations (item_id, member_id, reserved_at, status)
SELECT t.id, m.id, now() - interval '1 day', 'WAITING'
FROM m JOIN t ON t.rn = 1 + (m.rn - 1) % (SELECT count(*) FROM t)
WHERE m.rn <= 500;
COMMIT;
ANALYZE;
SELECT 'items', count(*) FROM items UNION ALL SELECT 'copies', count(*) FROM copies
UNION ALL SELECT 'active members', count(*) FROM members WHERE role = 'MEMBER' AND active
UNION ALL SELECT 'active loans', count(*) FROM loans WHERE status = 'ACTIVE'
UNION ALL SELECT 'waiting reservations', count(*) FROM reservations WHERE status = 'WAITING'
UNION ALL SELECT 'titles with waiting reservations', count(DISTINCT item_id) FROM reservations WHERE status = 'WAITING';

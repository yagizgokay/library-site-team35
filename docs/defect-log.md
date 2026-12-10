# Defect log

Classes: requirement ambiguity · logic · boundary · integration · configuration · concurrency · test design · process/documentation.
Label controlled diagnostic exercises as **exercise**.

| ID | Date | Symptom | Found by (test, review, CI, manual) | Affected requirement | Root cause | Severity | Class | Corrective action (work item, commit) | Regression evidence (test, CI run) | Lesson / prevention |
|---|---|---|---|---|---|---|---|---|---|---|
| D-01 | 2026-12-08 | In the Docker deployment a loan made on 2026-12-08 was due at `2026-12-22 23:59:59+00`, the end of the due day in UTC, instead of `20:59:59+00` (23:59:59 Europe/Istanbul). Loans became overdue 3 hours late; between 00:00 and 03:00 Istanbul time the lending day, hold deadlines and fine days fell on the wrong date | Manual: LIB-46 rollback rehearsal, reading the `loans` row ([evidence](evidence/docker/LIB-46-rollback-rehearsal.md)) | OQ-07 (§3 Overdue); SR-04; BR-03, BR-05, BR-11 | The `Clock` bean was `Clock.systemDefaultZone()`, and the container's default time zone is UTC. Every policy takes its zone from that clock. All tests replaced the clock with a fixed Istanbul clock, so none ran with the JVM default | Major | configuration | LIB-69: the clock runs in `library.time-zone` (Europe/Istanbul) from `application.yml`; commits `tdd/LIB-69-red`, `tdd/LIB-69-green` | `LibraryTimeZoneIT` starts the application with the JVM default set to UTC (RED: `expected: 2026-12-23T20:59:59Z but was: 2026-12-22T23:59:59Z`); Docker check on bb878bc: container default UTC, loan due `2026-12-22 20:59:59+00` | A fixed test clock hides how the real clock is built. Keep one test that starts the application with the deployment's defaults (here a UTC JVM), and read stored values in each deployment rehearsal, not only HTTP answers |
| D-02 | 2026-12-06 | The same LOANED copy returned at two desks at the same moment: both returns were accepted; for a late copy the second desk got the database's unique-key error on `fines` (`UQ_FINES_LOAN`) instead of "This copy is not on loan and cannot be returned." | Review of LIB-31 / PR #29: listed as an open gap in ADR-001 (Consequences) and the LIB-31 Jira comments, then taken into LIB-66 | UR-09; SR-15; BR-08; FS-02 | `LoanService.returnCopy` checked the copy state and then saved, with no lock (check-then-act). The lend path had locks since LIB-31; the return path did not | Major | concurrency | LIB-66 cycle 1 (Emir Furkan Oymak): member then copy locked as in `lend`, state checked again after the locks; `tdd/LIB-66-red`, `tdd/LIB-66-green`, PR #54 | `ConcurrentReturnIT` (10/10 RED runs failed on assertions, [LIB-66-red.txt](evidence/tdd/LIB-66-red.txt)); passes on H2 and PostgreSQL 16 ([LIB-66-postgres-verify.txt](evidence/docker/LIB-66-postgres-verify.txt)) | See pattern P1 below |
| D-03 | 2026-12-09 | A desk that read a copy's ACTIVE loan before another desk returned the copy and lent it again returned the old loan a second time: the copy was shown AVAILABLE while the new loan was ACTIVE | Review: İbrahim Yağız Gökay's review of PR #54 (the fix of D-02) | UR-09; SR-15; BR-08 | The loan was read before the locks and not read again after them, so the fix of D-02 still acted on stale data | Major | concurrency | LIB-66 cycle 1b (Emir Furkan Oymak): `refresh(loan)` after the locks; `tdd/LIB-66-c1b-red`, `tdd/LIB-66-c1b-green` | `ReturnAfterRelendIT` (5/5 RED runs failed, `expected: LOANED but was: AVAILABLE`, [LIB-66-c1b-red.txt](evidence/tdd/LIB-66-c1b-red.txt)); passes on PostgreSQL 16 ([LIB-66-c1b-postgres-verify.txt](evidence/docker/LIB-66-c1b-postgres-verify.txt)) | See pattern P1 below |
| D-04 | 2026-12-03 | Two reservations for one member at the same moment could create a sixth open reservation or two open reservations of the same title | Review: İsmet Özkan's review of PR #14 (LIB-35) | UR-04; BR-12; BR-13 | `ReservationService.reserve` ran its checks and then saved, with no lock and no database constraint (check-then-act) | Minor | concurrency | LIB-66 cycle 2 (Emir Furkan Oymak): member row locked before the checks; `tdd/LIB-66-c2-red`, `tdd/LIB-66-c2-green`, PR #55 | `ConcurrentReservationIT` (10/10 RED runs failed, `expected: 5L but was: 6L` and `expected: 1L but was: 2L`, [LIB-66-c2-red.txt](evidence/tdd/LIB-66-c2-red.txt)); passes on PostgreSQL 16 | See pattern P1 below |
| D-05 | 2026-12-08 | Two desks withdrawing the last two copies of a title at the same moment left its reservation WAITING; a reservation made while the last copy was withdrawn could stay WAITING for a withdrawn title | Review: Emir Furkan Oymak's review of PR #43 (LIB-40) | UR-06; SR-16; BR-18 | Neither `withdraw` nor `reserve` locked the title, so each transaction still saw the other copy in circulation (check-then-act across two rows) | Minor | concurrency | LIB-66 cycle 3 (Emir Furkan Oymak): title (item) row locked in `withdraw` and `reserve`; lock order member, item, copy; `tdd/LIB-66-c3-red`, `tdd/LIB-66-c3-green`, PR #61 | `ConcurrentWithdrawalIT` (10/10 RED runs failed, `expected: CANCELLED but was: WAITING`, [LIB-66-c3-red.txt](evidence/tdd/LIB-66-c3-red.txt)); passes on PostgreSQL 16 | See pattern P1 below |
| D-06 | 2026-12-09 | A reservation made while the title's last copy on loan was returned stayed WAITING although the copy went back on the shelf | Review: İbrahim Yağız Gökay's review of PR #55 (LIB-66 cycle 2) | UR-04; UR-09; SR-08; SR-15; BR-09 | The return looked for waiters without locking the title, so a reservation committing at the same moment was not seen (check-then-act across two rows) | Minor | concurrency | LIB-75 (İbrahim Yağız Gökay): `returnCopy` locks the title row (member, item, copy); `tdd/LIB-75-red`, `tdd/LIB-75-green`, PR #63 | `ReserveDuringReturnIT` (10/10 RED runs failed, [LIB-75-red.txt](evidence/tdd/LIB-75-red.txt)); passes on PostgreSQL 16 ([LIB-75-postgres-verify.txt](evidence/docker/LIB-75-postgres-verify.txt)) | See pattern P1 below |
| E-01 (**exercise**) | 2026-12-10 | Fault F04 (S1-Q17: a waiter at the borrowing limit gets a returned copy, `count < limit` changed to `count <= limit`) passed the whole test suite | Fault injection: LIB-51 (İsmet Özkan), 13 faults, 12 detected ([fault-injection.md](evidence/fault-injection.md)) | SR-08; S1-Q17 | Test design: the test for this rule gave the waiter three loans of the reserved title itself; the later LIB-34 rule (skip a waiter who already has the title on loan) skipped the waiter for that reason, so the limit check was no longer exercised | – (exercise; no wrong behaviour in the product) | test design | LIB-51: new test `ReturnAllocationIT.aWaiterAtTheBorrowingLimitWithOtherTitlesIsSkipped`; no production code changed; PR #66 | With F04 injected the new test fails (`expected: READY but was: WAITING`, [F04-new-test-with-fault.txt](evidence/fault-injection/F04-new-test-with-fault.txt)); passes on the correct code | See pattern P3 below |

## Analysis (LIB-52, 2026-12-10)

Six defects (D-01 to D-06) and one diagnostic exercise (E-01) up to 2026-12-10.

| | Count |
|---|---|
| Found by code review | 5 (D-02 to D-06) |
| Found in a deployment rehearsal | 1 (D-01) |
| Found by fault injection | 1 (E-01, exercise) |
| Found by an automated test before review | 0 |
| Class concurrency / configuration / test design | 5 / 1 / 1 |

### P1: check-then-act without a lock (D-02 to D-06)

Five of the six defects have the same shape: a service method reads some rows, decides, and then writes, while another desk can change the same rows in between. Each was found by a reviewer reading the code, not by a test, because every test then ran one request at a time. Two of them were found while reviewing the fix of an earlier one (D-03 in the fix of D-02, D-06 in the fix of D-04): fixing one race made the reviewer look at the neighbouring path.

Changes that came from this:
- **Development policy:** one lock order for every desk action, recorded in ADR-001 and extended with each fix (member, then item, then copy, reservation rows last).
- **Tests:** each fix has a concurrency integration test with two threads and latches that runs repeatedly on H2 and PostgreSQL 16 (`ConcurrentLoanIT`, `ConcurrentReturnIT`, `ReturnAfterRelendIT`, `ConcurrentReservationIT`, `ConcurrentWithdrawalIT`, `ReserveDuringReturnIT`).

### P2: the test set-up hides the deployment (D-01)

Every test used a fixed Istanbul clock, so none ran with the container's default time zone (UTC). The defect only showed when stored values were read during a deployment rehearsal.

Change that came from this:
- **Test:** `LibraryTimeZoneIT` starts the application with a UTC JVM default; the clock now takes its zone from `library.time-zone`.

### P3: a new rule can take over an old test (E-01)

When LIB-34 added "skip a waiter who already has the title on loan", the older borrowing-limit test kept passing, but for the new reason. Nothing showed that it no longer tested the limit until a fault was injected.

Change that came from this:
- **Test:** a new limit test whose waiter's loans are all of other titles.

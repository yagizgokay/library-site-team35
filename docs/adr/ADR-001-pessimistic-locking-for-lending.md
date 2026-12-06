# ADR-001: Pessimistic row locks on member and copy when lending

- Date: 2026-12-06 · Status: proposed (accepted when the LIB-31 pull request is approved)
- Related requirements: UR-09, SR-15, BR-01, BR-02; S1-Q26, S1-Q27; risk R-02; LIB-31

## Context
Two desks can work at the same moment (S1-Q01). `LoanService.lend` reads the copy state and counts the member's ACTIVE loans, then saves the loan. Under READ COMMITTED (the default of PostgreSQL and H2), a second desk does not see the first desk's uncommitted loan, so:
- the same copy could be lent twice (PR #8 review);
- a member with one free slot could get two loans and exceed the borrowing limit (PR #11 review).

`ConcurrentLoanIT` reproduced both on H2 before the change: two ACTIVE loans for one copy, and four loans for a member with limit 3 (`docs/evidence/tdd/LIB-31-red.txt`, `LIB-31-c2-red.txt`).

The desk that loses must be told "Copy was just lent by another desk." (S1-Q26) or get the borrowing-limit message (S1-Q27), and nothing may change for it.

## Decision
In `LoanService.lend`, inside its transaction:
1. Load the copy and the member as before, and keep the copy state seen at that moment (what the desk's preview showed).
2. Lock the **member** row, then the **copy** row, with `SELECT … FOR UPDATE` (`EntityManager.refresh(…, PESSIMISTIC_WRITE)`), which also reads both again.
3. If the copy was AVAILABLE before the lock and is LOANED after it, refuse with "Copy was just lent by another desk."; otherwise run the existing checks on the fresh state (the borrowing-limit count now sees the other desk's committed loan).

A second desk that lends the same copy or to the same member waits until the first desk commits or rolls back. Every lend takes the locks in the same order (member, then copy), so two lends cannot deadlock each other.

## Alternatives considered
- **Optimistic locking (`@Version` on `copies` and `members`).** No waiting, but the losing desk fails at commit with an `OptimisticLockException`. For the borrowing limit the member version must be forced up on every loan, and the loser must retry to find out whether it hit the limit (S1-Q27 message) or not. More code paths for the same result.
- **Database constraint only** (a partial unique index "one ACTIVE loan per copy"). Covers the same-copy case but not the borrowing limit, and partial indexes differ between H2 and PostgreSQL.
- **SERIALIZABLE isolation.** Protects both cases but makes every circulation transaction retryable, which the desk code does not handle.

## Consequences (trade-offs)
- Correct on both databases used (H2 in tests, PostgreSQL 16 in Docker); `ConcurrentLoanIT` passes repeatedly on both.
- Two lends of the same copy or to the same member are serialized. At two to four desks (S1-Q31) the wait is the length of one lend transaction.
- Two extra `SELECT … FOR UPDATE` statements per loan.
- Only lending is covered. Returns and reservations have similar check-then-save gaps (same copy returned at two desks; duplicate or sixth reservation, see the LIB-31 Jira comments); they need their own work item.

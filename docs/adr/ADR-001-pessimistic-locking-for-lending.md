# ADR-001: Pessimistic row locks on member and copy when lending

- Date: 2026-12-06 · Status: accepted (PR #29, reviewed by Emir Furkan Oymak)
- Related requirements: UR-09, SR-15, BR-01, BR-02, BR-08; S1-Q26, S1-Q27; risk R-02; LIB-31, LIB-66 (returns, reservations, withdrawals; also SR-16, BR-12, BR-13, BR-18)

## Context
Two desks can work at the same moment (S1-Q01). `LoanService.lend` reads the copy state and counts the member's ACTIVE loans, then saves the loan. Under READ COMMITTED (the default of PostgreSQL and H2), a second desk does not see the first desk's uncommitted loan, so:
- the same copy could be lent twice (PR #8 review);
- a member with one free slot could get two loans and exceed the borrowing limit (PR #11 review).

`ConcurrentLoanIT` reproduced both on H2 before the change: two ACTIVE loans for one copy, and four loans for a member with limit 3 (`docs/evidence/tdd/LIB-31-red.txt`, `LIB-31-c2-red.txt`).

The desk that loses must be told "Copy was just lent by another desk." (S1-Q26) or get the borrowing-limit message (S1-Q27), and nothing may change for it.

## Decision
In `LoanService.lend`, inside its transaction:
1. Load the copy and the member as before, and keep the copy state read at that moment, in the same transaction, a few milliseconds before the lock. This is not the desk's preview, which is a separate request.
2. Lock the **member** row, then the **copy** row, with `SELECT … FOR UPDATE` (`EntityManager.refresh(…, PESSIMISTIC_WRITE)`), which also reads both again.
3. If the copy was AVAILABLE before the lock and is LOANED after it, refuse with "Copy was just lent by another desk."; otherwise run the existing checks on the fresh state (the borrowing-limit count now sees the other desk's committed loan).

Which message the losing desk sees depends on when the other desk commits:
- during the losing desk's own lend transaction (between its first read and its lock): "Copy was just lent by another desk." (S1-Q26);
- earlier, between the losing desk's preview and its confirmation: "This copy is on loan, due back on <date>." (BR-01), because the copy is already LOANED when its lend transaction starts.

In both cases the copy is lent only once and nothing changes for the losing desk. Showing the S1-Q26 message in the second case as well would need the state shown in the preview to be sent with the confirmation; that belongs to the desk page (LIB-39).

A second desk that lends the same copy or to the same member waits until the first desk commits or rolls back. Every lend takes the locks in the same order (member, then copy), so two lends cannot deadlock each other.

## Alternatives considered
- **Optimistic locking (`@Version` on `copies` and `members`).** No waiting, but the losing desk fails at commit with an `OptimisticLockException`. For the borrowing limit the member version must be forced up on every loan, and the loser must retry to find out whether it hit the limit (S1-Q27 message) or not. More code paths for the same result.
- **Database constraint only** (a partial unique index "one ACTIVE loan per copy"). Covers the same-copy case but not the borrowing limit, and partial indexes differ between H2 and PostgreSQL.
- **SERIALIZABLE isolation.** Protects both cases but makes every circulation transaction retryable, which the desk code does not handle.

## Consequences (trade-offs)
- Correct on both databases used (H2 in tests, PostgreSQL 16 in Docker); `ConcurrentLoanIT` passes repeatedly on both.
- Two lends of the same copy or to the same member are serialized. At two to four desks (S1-Q31) the wait is the length of one lend transaction.
- Two extra `SELECT … FOR UPDATE` statements per loan.
- At first only lending was covered. Returns and reservations have similar check-then-save gaps (same copy returned at two desks; duplicate or sixth reservation, see the LIB-31 Jira comments); they need their own work item.
- That work item must keep one lock order across lending and returning. A return updates the copy and then inserts a fine that references the member row (a key-share lock), while a lend locks the member and then the copy; a return and a lend of the same copy to the same member at two desks could therefore deadlock. It is unlikely, and PostgreSQL would abort one of the two transactions (PR #29 review).

## Extension to returns (LIB-66, 2026-12-09)
`LoanService.returnCopy` takes the same locks in the same order: it finds the ACTIVE loan, locks the borrower's **member** row, then the **copy** row, reads both again, reads the loan again too, and refuses with "This copy is not on loan and cannot be returned." (BR-08) if the copy is no longer LOANED or the loan is no longer ACTIVE. The fine it may insert references the member row it already holds.

- Two desks returning the same copy: the second waits for the first one's commit, then is refused; the loan is returned once, at most one fine is recorded, and the copy goes to at most one waiter (SR-15). Before the change, `ConcurrentReturnIT` showed both returns accepted, and for a late copy the second desk got the database's unique-key error on `fines` instead of the BR-08 message (`docs/evidence/tdd/LIB-66-red.txt`).
- The loan is read before the locks. If another desk returns it and lends the copy again before this desk gets the locks, the copy is LOANED again but this loan is not ACTIVE any more; reading the loan again after the locks makes `Loan.returnCopy` refuse it, so the new loan stays ACTIVE and the first return keeps its time (PR #54 review). `ReturnAfterRelendIT` stops the second desk right after it has read the loan to make this order the same on every run; before the change the old loan was returned a second time and the copy shown on the shelf (`docs/evidence/tdd/LIB-66-c1b-red.txt`).
- Lock order for lending and returning is now one rule: **member, then copy**. A return and a lend never hold one of these rows while waiting for a row the other already holds, so they cannot deadlock each other. This is verified by reasoning, not by a test: the only rows a lend and a return can both lock are the same member and the same copy, and both take them in this order. The member lock in a return matters for a late copy: the fine it inserts references the member row, and on PostgreSQL that foreign-key check takes a lock on the member row. A return that locked only the copy could then hold the copy while waiting for the member, while a lend of the same copy to the same member holds the member and waits for the copy. Taking the member first removes that cycle.
- `ConcurrentReturnIT` passes repeatedly on H2 and on PostgreSQL 16 (`docs/evidence/docker/LIB-66-postgres-verify.txt`); `ReturnAfterRelendIT` too (`docs/evidence/docker/LIB-66-c1b-postgres-verify.txt`).
- Reservations follow below; withdrawals are the last cycle of LIB-66.

## Extension to reservations (LIB-66 cycle 2, 2026-12-09)
`ReservationService.reserve` locks the **member** row (`SELECT … FOR UPDATE`) and reads it again before its checks. A second reservation for the same member waits for the first one's commit and then counts it, so neither a duplicate open reservation of one title (BR-12) nor a sixth open reservation (BR-13) can slip through; the second request gets "You have already reserved this title." or "You already have 5 open reservations (limit 5)." Reservations by different members do not wait for each other.

- Member first, as in lending and returning.
- Before the change, `ConcurrentReservationIT` showed 6 open reservations and two open reservations of one title (`docs/evidence/tdd/LIB-66-c2-red.txt`). It passes repeatedly on H2 and PostgreSQL 16 (`docs/evidence/docker/LIB-66-c2-postgres-verify.txt`).

## Extension to withdrawals (LIB-66 cycle 3, 2026-12-10)
`WithdrawalService.withdraw` locks the title's **item** row before the copy row, and `ReservationService.reserve` locks the item row after the member row. A withdrawal and a reservation of the same title, or two withdrawals of copies of the same title, now run one after the other, so the last-copy check (BR-18) always sees the other one's result.

- Two desks withdrawing the last two copies of a title: the second waits for the first one's commit, sees that its copy is the last one and cancels the waiting reservations with the reason "title withdrawn" (SR-16, BR-18).
- A reservation while the last copy is withdrawn: it waits for the withdrawal and is then refused with "All copies of this title are withdrawn; it cannot be reserved."; if the reservation commits first, the withdrawal sees it and cancels it. No WAITING reservation is left for a withdrawn title.
- One lock order for all desk actions: **member, then item, then copy, with reservation rows last**. Lending takes member and copy, returning takes member, item and copy (LIB-75), reserving takes member and item, withdrawing takes item and copy; none takes them the other way round. Reservation rows are locked or updated after the copy (a return giving the copy to a waiter, hold expiry, a withdrawal cancelling WAITING reservations); the one exception is cancelling a WAITING reservation that turns out READY (reservation, then copy), explained in `ReservationService.cancel` (PR #42 review): only a desk collecting that same hold can then hold the copy, and if the two deadlock the database aborts one of them (PR #61 review).
- Before the change, `ConcurrentWithdrawalIT` showed the reservation still WAITING after both withdrawals and the reservation refused as if a copy were on the shelf (`docs/evidence/tdd/LIB-66-c3-red.txt`). It passes repeatedly on H2 and PostgreSQL 16 (`docs/evidence/docker/LIB-66-c3-postgres-verify.txt`).

## Extension to a reservation during a return (LIB-75, 2026-12-10)
`LoanService.returnCopy` locks the title's **item** row after the member row and before the copy row, as a reservation does. A return of a title's copy and a reservation of the same title now run one after the other:

- The return commits first: the reservation waits for it, then sees the copy on the shelf and is refused with "A copy of this title is on the shelf; borrow it at the desk."
- The reservation commits first: the return waits for it, then finds the new WAITING reservation and sets the copy aside for that member (READY, copy RESERVED; SR-08).
- The lock order stays member, then item, then copy, with reservation rows last. Returns of copies of other titles and reservations of other titles do not wait for each other. Two returns of different copies of the same title now run one after the other; each takes milliseconds, and it also stops two returns from offering copies to the same waiter at once.
- Before the change, `ReserveDuringReturnIT` showed a WAITING reservation with the copy on the shelf in both orders (`docs/evidence/tdd/LIB-75-red.txt`). It passes repeatedly on H2 and PostgreSQL 16 with the other concurrency, return and reservation tests (`docs/evidence/docker/LIB-75-postgres-verify.txt`).

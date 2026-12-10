# Software Requirements Specification — Library Site

Version: 0.5.23 (first baseline 0.2 of 2026-12-02) · Owner: İsmet Özkan (requirements coordination) · Change history: §15 · Changes after the baseline: [change-log.md](change-log.md)

> Educational SRS adapted from Sommerville Ch. 4 / ISO/IEC/IEEE 29148 principles. Requirements evolve iteratively; update this file, do not copy it.

## 1. Introduction
### 1.1 Purpose
Requirements for a web system for the circulation desk of a university library (course topic 15). Version 0.2 is the first baseline (LIB-21): user requirements, business rules and glossary. System requirements, NFRs, form-based specifications and scenarios follow in SRS v1 (LIB-22, LIB-55).

Sources: client session 1 ([record](client-sessions/session-1-2026-12-01.md), answers cited as S1-Qxx) and the [document analysis](document-analysis.md) (DA-xx). The client is simulated; see [stakeholders](../stakeholders.md).

### 1.2 Product scope (problem, intended outcome)
Circulation rules are applied by hand today: unavailable copies are promised, reservation queues are unfair and two desks can act on the same copy at once. The system enforces the rules for loans, returns, reservations and withdrawals, gives librarians the reason for every refusal and shows members real availability and their queue position. It also calculates a simulated fine when an overdue copy is returned and lets a librarian clear the fine after payment at the desk (UR-07).

### 1.3 Out of scope / deferred features
- Fine payment processing: fines are calculated and shown; payment happens at the desk and the librarian clears the fine (S1-Q11).
- E-mail or SMS notifications, renewals, barcode scanners and other hardware (S1-Q20, S1-Q36).
- Library-use-only items until the Library Board decides (OQ-01).
- External visitors: they may read in the library but cannot borrow and have no account (S1-Q02).

## 2. Stakeholders
See [../stakeholders.md](../stakeholders.md).

## 3. Glossary
| Term | Definition |
|---|---|
| Item | A title in the catalogue, identified by its ISBN. It has one or more copies (S1-Q06). |
| Copy | One physical exemplar of an item, identified by a unique barcode. Each copy has its own state: AVAILABLE, LOANED, RESERVED (on the hold shelf) or WITHDRAWN (S1-Q06). |
| Loan | The lending of one copy to one member by a librarian, with a loan date and a due date. A loan is ACTIVE until the copy is returned. |
| Overdue | An active loan whose due date has passed (S1-Q11). Working assumption (OQ-07): the loan is due at the end of its due day, 23:59:59 library time (Europe/Istanbul), so it is overdue at any moment after 23:59:59.000, which in whole seconds is from 00:00:00 of the following day. |
| Reservation | A member's request for an item when no copy is available. It waits in the item's queue, ordered by reservation time, until a copy is set aside for it (S1-Q14, S1-Q16). |
| Hold | A returned copy set aside for the reservation at the head of the eligible queue. The member has the hold window to collect it (S1-Q18). |
| Hold window | 3 days normally, 2 calendar days (48 h) in exam periods, counted from the moment the copy is set aside (S1-Q18). In exam periods the hold is still valid exactly at the deadline; that the normal 3 days are 72 hours from the set-aside moment under the same deadline rule is a working assumption (OQ-06). |
| Hold shelf | The shelf behind the desk where a librarian places held copies (S1-Q16). |
| Member category | UNDERGRADUATE, GRADUATE (master's and PhD), ACADEMIC (academic staff) or ADMINISTRATIVE (administrative staff). A person with two statuses counts in the higher category (S1-Q02). |
| Opening day | A day the circulation desk is open: Monday–Saturday except official holidays (S1-Q35). |
| Exam period | A date range in which the shorter hold window applies. Who defines the dates is open (OQ-06). |
| Fine | A simulated amount calculated on return for each overdue day after a grace period, per category and capped per item; shown to the member and librarian, never paid through the system (S1-Q11). |

## 4. User requirements (min. 6)
| ID | Statement | Level/Nature | Source | Priority | Status | Version |
|---|---|---|---|---|---|---|
| UR-01 | A librarian shall be able to lend an available copy to a member after checking a preview of the member, the copy and the calculated due date. | User / Functional | S1-Q04, S1-Q13; DA-03 | Must | Agreed | 0.2 |
| UR-02 | A librarian shall be able to record the return of a loaned copy; the system then passes the copy to the next eligible reservation or back to the shelf. | User / Functional | S1-Q16, S1-Q17, S1-Q22 | Must | Agreed | 0.2 |
| UR-03 | A member shall be able to search the catalogue and see, for each item, the number of available copies out of the total and, when none is available, the earliest due date. | User / Functional | S1-Q08; DA-01 | Must | Agreed | 0.2 |
| UR-04 | A member shall be able to reserve an item when no copy is available, see their own position in the queue and cancel their reservation. | User / Functional | S1-Q05, S1-Q14, S1-Q21; DA-08 | Must | Agreed | 0.2 |
| UR-05 | A member shall be able to see their own loans with due dates and their reservations (with the pickup deadline when ready). Their fine balance is covered by UR-07. | User / Functional | S1-Q04, S1-Q18, S1-Q20; DA-12 | Must | Agreed | 0.2 |
| UR-06 | A librarian shall be able to withdraw an available copy, giving a reason. | User / Functional | S1-Q23, S1-Q24; DA-14 | Should | Agreed | 0.2 |
| UR-07 | The system shall calculate a fine when an overdue copy is returned and show the member's fine balance to the member and the librarian; a librarian shall be able to clear the fine after payment at the desk. | User / Functional | S1-Q04, S1-Q11 | Should | Agreed (tariff open, OQ-03) | 0.2 |
| UR-08 | Only librarians shall be able to lend, record returns, withdraw copies and clear fines; members shall see only their own data. | User / Functional | S1-Q03, S1-Q04, S1-Q05 | Must | Agreed | 0.2 |
| UR-09 | The system shall apply the same rules at all desks when they act at the same time: a copy is never lent twice and a returned copy never goes to two members. | User / Functional | S1-Q26, S1-Q27, S1-Q28 | Must | Agreed | 0.2 |

Priority follows the client's ranking (S1-Q36): loans, returns and the reservation queue first; fines third.

## 5. Business rules
| ID | Rule | Source | Rationale |
|---|---|---|---|
| **Loans** | | | |
| BR-01 | Only an AVAILABLE copy can be lent. A LOANED copy is refused with "This copy is on loan, due back on <date>"; a copy held for another member with "This copy is held for another member until <date>". | S1-Q06, S1-Q29 | Copies have independent states |
| BR-02 | A member may have at most **3** active loans, whatever their category. | S1-Q09, OQ-02 | Category limits (3 / 4 / 5 / 3) wait for Board ratification; change request LIB-48 |
| BR-03 | The loan period is 14 calendar days for UNDERGRADUATE, GRADUATE and ADMINISTRATIVE members and 30 for ACADEMIC members. | S1-Q10 | Library's own values; they differ from the regulation (DA, F6) |
| BR-04 | A due date that falls on a closed day (Sunday or an official holiday) moves to the next opening day. | S1-Q10, S1-Q35 | |
| BR-05 | A member with an overdue loan, or with unpaid fines above the configured blocking threshold, cannot borrow or reserve until the copy is returned and the fines are cleared. Returning an overdue copy lifts the overdue block, but the fine calculated on that return (BR-11) blocks at once until a librarian clears it. | S1-Q11; DA-13 | Threshold is a working assumption: 0 TL, so any unpaid fine blocks (OQ-05) |
| BR-06 | An inactive member (left or graduated) cannot borrow or reserve, but can return copies and settle fines. | S1-Q12; DA-15 | |
| BR-07 | A person with two statuses is treated in the higher category. | S1-Q02; DA-07 | |
| **Returns** | | | |
| BR-08 | Only a LOANED copy can be returned. Otherwise the return is refused with "This copy is not on loan and cannot be returned." and nothing changes. | S1-Q22 | |
| BR-09 | A returned copy goes to the earliest waiting reservation by reservation time whose member is eligible; members at their limit, inactive or blocked are skipped and keep their place. A member who already has the title on loan is skipped too (**working assumption**, DT-01 R5; confirm in LIB-56). With no eligible waiter the copy becomes AVAILABLE. | S1-Q16, S1-Q17; DA-09 | Fair queue (client priority 2) |
| BR-10 | When two copies of an item are returned at the same time, each goes to a different eligible waiter; one reservation never receives two copies. | S1-Q28 | |
| BR-11 | On return of an overdue copy the fine = (days overdue − grace period) × daily rate of the member's category, capped per item. | S1-Q11 | Working-assumption tariff (OQ-03), in configuration: UNDERGRADUATE 10 TL/day after 24 h, max 200 TL; GRADUATE and ADMINISTRATIVE 5 TL/day after 48 h, max 150 TL; ACADEMIC 2 TL/day after 5 days, max 100 TL per item. Calendar or opening days (Q9) and the rounding of part days (OQ-10) are open |
| **Reservations** | | | |
| BR-12 | An item can be reserved only when no copy is AVAILABLE and at least one copy is not WITHDRAWN, and not by a member who already has it on loan or has a waiting or ready reservation for it. | S1-Q14; DA-08 | If a copy is on the shelf, the member borrows it at the desk |
| BR-13 | A member may have at most **5** open reservations (waiting or ready). | S1-Q15 | Fixed ceiling instead of the regulation's link to the borrowing limit (DA-11) |
| BR-14 | A hold lasts for the hold window: 3 days normally, 2 calendar days (48 h) in exam periods, counted from the moment the copy is set aside. In exam periods the hold is still valid at the deadline. The normal 3 days are 72 hours from the set-aside moment, with the same deadline rule (**working assumption, OQ-06**). | S1-Q18 | Exam period dates and the unit of the normal window open (OQ-06) |
| BR-15 | A hold not collected by its deadline expires and its reservation is removed; the copy goes to the next eligible waiter or back to the shelf. The member must reserve again. | S1-Q19 | |
| BR-16 | A member can cancel their own waiting or ready reservation; a librarian can cancel any. Cancelling a ready reservation releases the copy as in BR-15. | S1-Q21 | |
| **Withdrawals** | | | |
| BR-17 | Only an AVAILABLE copy can be withdrawn, with a mandatory reason: lost, damaged, outdated or other. | S1-Q23, S1-Q24 | Inventory audits need the reason. DA-14 names only lost and damaged; outdated and other come from S1-Q23 |
| BR-18 | When the last non-withdrawn copy of an item is withdrawn, all its waiting reservations are cancelled with the reason "title withdrawn". | S1-Q25 | A held (RESERVED) copy cannot be withdrawn (BR-17); its ready reservation must first be cancelled (BR-16) |
| **General** | | | |
| BR-19 | A member never sees who holds a copy or who is ahead in the queue. | S1-Q05 | Privacy (KVKK) |
| BR-20 | Borrowing limits, loan periods, the hold window, exam periods, official holidays, fine rates, grace periods, caps and the unpaid-fine blocking threshold are configuration values, not fixed in the program. | S1-Q37; S1-Q11, S1-Q35 | The Board changes them regularly. The ceiling of 5 open reservations (BR-13) is fixed on purpose. Who maintains the holiday list is open (OQ-11) |

## 6. System requirements (min. 12)
Classification is two-dimensional: level (user / system) × nature (functional / non-functional). Status: **Agreed** = built on a confirmed client decision; **Assumption** = rests on a working assumption from §12. The verification column names the automated tests that check the requirement today; "planned" means no test exists yet. Error outcomes are part of each statement: a refused action changes nothing.

| ID | Statement | Class | Source | Rationale | Priority | Depends on | Status | Ver. | Verification |
|---|---|---|---|---|---|---|---|---|---|
| SR-01 | The system shall lend a copy only when its state is AVAILABLE, storing an ACTIVE loan dated by the system clock and setting the copy to LOANED. A LOANED copy shall be refused with "This copy is on loan, due back on <date>.", a copy held for another member with "This copy is held for another member until <date>." and a WITHDRAWN copy with a refusal (exact text open, OQ-09); in every refusal nothing changes. | System / Functional | UR-01; BR-01; S1-Q06, S1-Q29 | Copies have independent states; a copy is never promised twice | Must | SR-03 | Agreed | 0.4 | Unit test: `CopyLendingTest`; integration test: `LoanServiceIT`, `ReturnAllocationIT.aReservedCopyCannotBeLentToAnotherMemberAndNothingChanges` (held-copy text, LIB-39); acceptance test: `DeskPageIT` |
| SR-02 | The system shall refuse a loan to a member who already has 3 active loans, with "<member> already has <n> items on loan (limit <k>)."; a member with fewer than 3 shall be able to borrow. A returned loan no longer counts. | System / Functional | UR-01; BR-02; S1-Q09, S1-Q29 | Same limit for every category until the Board ratifies (OQ-02, LIB-48) | Must | SR-01, SR-17 | Assumption (OQ-02) | 0.4 | Integration test: `LoanServiceIT` (below, at the limit, returned loan) |
| SR-03 | The system shall set the due date to the loan date plus 14 calendar days (UNDERGRADUATE, GRADUATE, ADMINISTRATIVE) or 30 calendar days (ACADEMIC), moved to the next opening day when it falls on a Sunday or an official holiday. | System / Functional | UR-01; BR-03, BR-04; S1-Q10, S1-Q35 | Library's own loan periods (AM-04) | Must | SR-17 | Agreed | 0.4 | Unit test: `LoanPeriodPolicyTest`; configuration test: `LoanPeriodPolicyConfigIT` |
| SR-04 | The system shall refuse a loan or a reservation to a member who has an overdue loan or whose unpaid fines are above the configured blocking threshold (0 TL, so any unpaid fine blocks). A loan is overdue at any moment after 23:59:59.000 Europe/Istanbul on its due day. | System / Functional | BR-05; S1-Q11; DA-13; OQ-07 | Overdue blocking is the client's third priority (S1-Q36) | Must | SR-01, SR-10, SR-15 | Assumption (OQ-05, OQ-07) | 0.4 | Integration test: `LoanServiceIT` (overdue, due today; refusal "<member> cannot borrow: <n> overdue item(s).", LIB-39), `ReservationServiceIT` (overdue), `UnpaidFineBlockIT` (unpaid fines block a loan, the preview, a reservation and a waiter's turn; one message for both reasons, S1-Q29; returns are never blocked; LIB-64), `UnpaidFineThresholdIT` (only fines above a configured threshold block) |
| SR-05 | The system shall refuse a loan or a reservation to an inactive member, and shall still let a librarian record the return of that member's copies. | System / Functional | BR-06; S1-Q12; DA-15 | Members who leave must still be able to clear their account | Must | SR-01, SR-06, SR-10 | Agreed | 0.4 | Unit test: `CopyLendingTest.inactiveMemberCannotBorrowAndTheCopyStaysAvailable`; integration test: `ReservationServiceIT.anInactiveMemberCannotReserveAndNothingChanges`, `ReturnAllocationIT.anInactiveHolderIsRefusedAndTheHoldStaysOnTheShelf`; return by an inactive member planned |
| SR-06 | The system shall record a return only for a LOANED copy, closing the loan at the clock time of the return. Any other copy shall be refused with "This copy is not on loan and cannot be returned." and nothing changes. | System / Functional | UR-02; BR-08; S1-Q22 | Prevents false returns | Must | SR-01 | Agreed | 0.4 | Unit test: `CopyReturnTest`; integration test: `LoanServiceIT` (return cases) |
| SR-07 | On a return the system shall give the copy to the earliest WAITING reservation whose member is eligible (decision table DT-01), skipping ineligible members who keep their place; with no eligible waiter the copy becomes AVAILABLE. Two copies returned at the same time go to two different waiters. | System / Functional | UR-02; BR-09, BR-10; S1-Q16, S1-Q17, S1-Q28 | Fair queue is the client's second priority (S1-Q36) | Must | SR-04, SR-05, SR-06, SR-08 | Agreed (R5 of DT-01: Assumption) | 0.4 | Integration test: `ReturnAllocationIT` |
| SR-08 | The system shall set a hold deadline when a copy is set aside: 72 hours later outside an exam period, 48 hours later inside one; the hold is still valid exactly at the deadline. | System / Functional | BR-14; S1-Q18 | Hold window from the client; exam period dates in configuration | Must | SR-07, SR-17 | Assumption (OQ-06) | 0.4 | Unit test: `HoldWindowPolicyTest`; configuration test: `HoldWindowPolicyConfigIT` |
| SR-09 | When a hold deadline has passed without the copy being collected, the system shall remove the reservation and pass the copy to the next eligible waiter or back to the shelf, as in SR-07. Expiry is triggered by a scheduled check every `library.hold-expiry.interval` (default 5 minutes, LIB-37, review V-16), so a hold can outlive its deadline by at most one interval; the expired reservation is kept as EXPIRED and leaves the queue. | System / Functional | BR-15; S1-Q19 | A copy must not stay on the hold shelf forever | Must | SR-07, SR-08 | Agreed | 0.4 | Unit test: `ReservationHoldTest`; integration test: `HoldExpiryIT` (deadline boundary, expiry to the shelf and to the next waiter), `HoldExpiryJobIT` (scheduled job) |
| SR-10 | The system shall let a member reserve a title only when no copy is AVAILABLE, at least one copy is not WITHDRAWN, the member does not already have the title on loan or a waiting or ready reservation for it, and the member has fewer than 5 open (waiting or ready) reservations. The reservation is dated by the system clock and the member sees their position in the queue. | System / Functional | UR-04; BR-12, BR-13; S1-Q14, S1-Q15 | Fixed ceiling instead of the regulation's link to the borrowing limit (AM-03) | Must | SR-04, SR-05 | Agreed | 0.4 | Integration test: `ReservationServiceIT`; concurrency: `ConcurrentReservationIT` (two reservations for one member at once: no duplicate title, no sixth open reservation; LIB-66, ADR-001, also on PostgreSQL 16); page: `CatalogueReservePageIT` (reserve from the catalogue, queue position, refusals; LIB-71, also on PostgreSQL 16) |
| SR-11 | The system shall let a member cancel their own waiting or ready reservation and a librarian cancel any reservation; cancelling a ready reservation releases the copy as in SR-09. | System / Functional | UR-04; BR-16; S1-Q21 | | Should | SR-09, SR-10 | Agreed | 0.4 | Integration tests: `ReservationCancelIT`; pages: `ReservationCancelPageIT` (own reservations only, librarian cancels any) |
| SR-12 | The system shall search titles by title, author or ISBN, ignoring case, and show for each the number of available copies out of the non-withdrawn total and, when none is available, the earliest due date. An empty search or a search with no match shows a message instead of an error. | System / Functional | UR-03; S1-Q08; DA-01 | Members see real availability before coming to the desk | Must | | Agreed | 0.4 | Integration test: `CatalogueServiceIT`; page: `CataloguePageIT` (LIB-70) |
| SR-13 | The system shall never show a member who holds a copy or who is ahead of them in a reservation queue; a member sees only their own loans, reservations and fines. | System / Functional | UR-08; BR-19; S1-Q05 | Privacy (KVKK) | Must | SR-12, SR-14 | Agreed | 0.4 | Integration tests: `CatalogueServiceIT.searchResultsNeverCarryWhoHoldsACopy`, `MemberLoanServiceIT`; page: `MyLoansPageIT.aMemberCannotSeeAnotherMembersLoansEvenByNamingThemInTheRequest`, `MyFinesPageIT.aMemberNeverSeesAnotherMembersFines`, `CataloguePageIT.thePageNeverShowsWhoHasACopyOnLoan`, `MyReservationsPageIT.anotherMembersReservationsAreNeverShown` |
| SR-14 | The system shall require sign-in with a password stored as a BCrypt hash, and shall allow lending, returns, withdrawals and clearing fines only to users with the LIBRARIAN role; a member opening a librarian page gets HTTP 403. | System / Functional | UR-08; S1-Q03, S1-Q04 | Only librarians act at the desk | Must | | Agreed | 0.4 | Integration test: `SignInIT`; clearing a fine is also refused in the service to a user without the LIBRARIAN role (`FineClearingIT`, LIB-63) and on the desk page (`DeskFinesPageIT.aMemberCannotLookUpPreviewOrClearFines`, LIB-74) |
| SR-15 | When two desks act at the same time, the system shall let exactly one of two loans of the same copy succeed (the other desk sees "Copy was just lent by another desk."), shall never let a member exceed the borrowing limit through parallel loans, and shall never give one returned copy to two members. | System / Functional | UR-09; S1-Q26, S1-Q27, S1-Q28 | Two desks work in parallel at peak times (S1-Q01) | Must | SR-01, SR-02, SR-07 | Agreed | 0.4 | Concurrency integration test: `ConcurrentLoanIT` (same copy, borrowing limit; LIB-31, ADR-001), `ConcurrentReturnIT` (one copy returned at two desks at once: returned once, one fine, held for one waiter; LIB-66, ADR-001), `ReturnAfterRelendIT` (a return that read the loan before the copy was returned and lent again does not return it twice; LIB-66), `ReserveDuringReturnIT` (a reservation at the moment the last copy is returned is refused because the copy is on the shelf, or gets the copy as a hold; LIB-75), all also run on PostgreSQL 16 |
| SR-16 | The system shall let a librarian withdraw only an AVAILABLE copy, with a mandatory reason (lost, damaged, outdated, other). When the last non-withdrawn copy of a title is withdrawn, all its waiting reservations are cancelled with the reason "title withdrawn". | System / Functional | UR-06; BR-17, BR-18; S1-Q23–S1-Q25 | Inventory audits need the reason | Should | SR-14 | Agreed | 0.4 | Unit test: `CopyWithdrawalTest`; integration test: `WithdrawalServiceIT`; page: `WithdrawPageIT` (refusal wording is a team assumption, as for FS-01/FS-02); concurrency: `ConcurrentWithdrawalIT` (the last two copies withdrawn at two desks at once cancel the waiting reservation; a reservation while the last copy is withdrawn is refused; LIB-66, ADR-001, also on PostgreSQL 16) |
| SR-17 | The system shall read borrowing limits, loan periods, the hold window, exam periods, official holidays, fine rates, grace periods, caps and the unpaid-fine blocking threshold from configuration (the ceiling of 5 open reservations is fixed on purpose, BR-13), and the shipped configuration shall be checked by a test. | System / Functional | BR-20; S1-Q37 | The Board changes these values regularly | Must | | Agreed | 0.4 | Configuration test: `LoanPeriodPolicyConfigIT`, `HoldWindowPolicyConfigIT`. The borrowing limit is already read from configuration (`library.borrowing-limit`) but has no shipped-configuration test yet; fine tariff: `FinePolicyConfigIT`; unpaid-fine blocking threshold (0 TL): `UnpaidFineBlockPolicyConfigIT` (LIB-64) |
| SR-18 | On the return of an overdue copy the system shall record an unpaid fine = (days overdue − grace period) × the daily rate of the member's category, capped per item, show the balance to the member and the librarian, and let only a librarian clear it. | System / Functional | UR-07; BR-11; S1-Q11 | Fines are simulated; no payment in the system | Should | SR-06, SR-14, SR-17 | Assumption (OQ-03, Q9, OQ-10) | 0.4 | Unit test: `FinePolicyTest`; integration test: `OverdueFineIT` (calculation and recording of the unpaid fine, LIB-61); configuration test: `FinePolicyConfigIT`. Balance shown to the member (`MemberFineServiceIT`, `MyFinesPageIT`) and in the librarian's loan preview (`DeskOperationsIT`, `MyFinesPageIT`), no payment form (LIB-62). Clearing: `FineClearingIT` (a librarian clears an unpaid fine, which keeps the time and the librarian; a member is refused; a cleared fine cannot be cleared again; clearing the last unpaid fine lifts the BR-05 block, LIB-63). Desk page: `DeskFineServiceIT`, `DeskFinesPageIT` (the librarian looks up a member's unpaid fines, previews one and confirms the payment to clear it; an unknown member or fine and an already cleared fine are refused in plain language, LIB-74) |

## 7. Non-functional requirements (min. 4, measurable)
Thresholds come from the client (S1-Q31–S1-Q35). The reference data set is the client's estimate in S1-Q32. Where the client gave no number, the row says so; the team does not set one on its own.

| ID | Requirement | Measure | Threshold | Conditions (workload, data, environment / participants, tasks) | Verification |
|---|---|---|---|---|---|
| NFR-01 | Loans and returns are confirmed quickly at the desk | Server response time from the confirm request to the confirmation page, 95th percentile | ≤ 2 s | Workload: 2–4 librarians and up to 40 members using the system at the same time, at the busiest time (S1-Q31). Data: 5,000 titles, 12,000 copies, 2,000 active members, 3,000 active loans, 500 waiting reservations. Environment (team choice, not from the client): the Docker Compose test environment with PostgreSQL 16 (S1-Q31, S1-Q32) | Load test: planned |
| NFR-02 | Catalogue search answers quickly | Server response time of a search request, 95th percentile | ≤ 3 s | Same workload, data and environment as NFR-01 (S1-Q31, S1-Q32) | Load test: planned |
| NFR-03 | A new desk assistant can learn the desk functions quickly | Time until the participant completes every desk task without help | ≤ 30 min | Participants: people who have not used the system, in the role of a new desk assistant. Tasks: lend, record a return, cancel a reservation, withdraw a copy, clear a fine (S1-Q04, S1-Q33). Number of participants: not set by the client (open) | Usability test: planned |
| NFR-04 | A loan takes few steps and works from the keyboard | Number of steps (screens confirmed) per loan; actions possible without a mouse | ≤ 3 steps (enter barcode and member → check preview → confirm with Enter); every desk action reachable with Tab and Enter | Participants: librarian role. Task: one loan of an available copy to an eligible member. Environment: desk monitor 1366×768 (S1-Q13, S1-Q33, S1-Q34) | Usability test / inspection: planned |
| NFR-05 | Desk pages fit the desk monitors | Horizontal scrolling on each desk page | None at 1366×768 | Environment: desktop browser at 1366×768 (S1-Q34). "Clear contrast and readable font size" has no number from the client: open, to ask in session 2 (LIB-56) | Inspection of each desk page: planned |
| NFR-06 | The system is available during desk hours | Share of desk hours in which the health check reports UP | ≥ 99.5 % | Desk hours Mon–Fri 08:30–22:00, Sat 10:00–17:00; closed Sundays and official holidays (S1-Q35) | Health-check monitoring of the test environment: planned |

## 8. Organizational / development requirements
These constrain how the team builds the system, not what the system does. Sources are the agreed working documents.

| ID | Requirement | Source | Verification |
|---|---|---|---|
| OR-01 | Every change reaches `main` through a pull request approved by a member who is not its author; nobody pushes to `main` directly. | [CONTRIBUTING](../../CONTRIBUTING.md) §2, §4 | Branch protection on `main` |
| OR-02 | The CI job "Build & Test" (`./mvnw -B clean verify`) must pass on the pull request before merge, and the branch must be up to date with `main` with all review conversations resolved. | CONTRIBUTING §2; [Definition of Done](../kanban/definition-of-done.md) | Branch protection; CI run on each PR |
| OR-03 | Core business rules (`service` and `domain` packages) are developed test-first; each cycle has a RED that fails on an assertion, a GREEN, tags `tdd/LIB-<n>-red` / `-green`, saved output and a row in the TDD log. | CONTRIBUTING §3; Definition of Done | [tdd-evidence.md](../tdd-evidence.md) and its reproduction check |
| OR-04 | Line coverage of the `service` and `domain` packages is at least 80 %; the build fails below it. | Definition of Done; `pom.xml` (`coverage.core.minimum`) | JaCoCo gate in `./mvnw clean verify`; [coverage report](../evidence/coverage/core-coverage.md) |
| OR-05 | Pull requests are merged with a merge commit (no squash or rebase), so RED/GREEN/REFACTOR commits stay in the history. | CONTRIBUTING §2 | Repository merge settings |
| OR-06 | Each member commits with their own Git identity; significant use of generative AI is recorded in the AI usage log. | CONTRIBUTING §1 | Commit authors; [ai-usage.md](../ai-usage.md) |
| OR-07 | The repository holds only synthetic data and no credentials. | CONTRIBUTING §5 | Review |
| OR-08 | Every change to an agreed user requirement or business rule after the baseline is recorded in the change log before it is implemented. | [change-log.md](change-log.md) | Review of PRs that touch requirements |
| OR-09 | Work flows through the Kanban board with WIP limits of 4 in Ready, In Progress and Review; an item leaves a column only when that column's exit policy is met. | [Workflow policies](../kanban/workflow-policies.md) | Jira board; [wip-breaches.md](../kanban/wip-breaches.md) |
| OR-10 | Business rules read the current time only from the injected `Clock`. | Team design note to S1-Q16/S1-Q18 (session 1 record §10) | Tests that fix the clock (e.g. `LoanServiceIT`, `ReturnAllocationIT`) |

## 9. Form-based specifications (min. 2)
Rule-rich desk operations. Every check is made again at the moment of confirmation, and a refused operation changes nothing. Messages are given in English (S1-Q30). Items marked **team assumption** are not client decisions.

### 9.1 FS-01 — Lend a copy
| Field | Description |
|---|---|
| Function | Lend a copy (UR-01) |
| Description | A librarian lends one copy to one member in three steps: enter the barcode and the member, check the preview, confirm with Enter (S1-Q13, S1-Q33, NFR-04). |
| Inputs | Copy barcode; member username; the librarian's confirmation. |
| Source | A signed-in librarian at a desk (UR-08). Time comes from the system clock, Europe/Istanbul. |
| Pre-conditions | The user is signed in as a librarian. The barcode and the username exist (**team assumption:** an unknown barcode or username is refused with "No copy with barcode <barcode>." or "No member with username <username>." and nothing changes). |
| Action | 1. The librarian enters the copy barcode and the member. 2. Show the preview: member's full name and category, active loans against the limit, fine balance, title, barcode, copy state and the calculated due date (S1-Q13). 3. On confirmation with Enter, check the rules again and, if they all hold, create the loan. Due date = lending day + 14 days (UNDERGRADUATE, GRADUATE, ADMINISTRATIVE) or + 30 days (ACADEMIC) (BR-03), moved to the next opening day if it is a Sunday or an official holiday (BR-04); due at 23:59:59 of that day (OQ-07). |
| Outputs | A confirmation with the title, barcode and due date. |
| Post-conditions | One new ACTIVE loan for this copy and member. The copy is LOANED. The member has one more active loan. If the copy was on the hold shelf for this member, their READY reservation is FULFILLED (§10). |
| Error outcomes | Each refusal leaves copy, member, loans and reservations unchanged. <br>• Copy LOANED: "This copy is on loan, due back on <date>." (BR-01) <br>• Copy RESERVED for another member: "This copy is held for another member until <date>." (BR-01) <br>• Copy WITHDRAWN: refused; wording open (OQ-09) <br>• Member inactive: refused (BR-06) <br>• Member has an overdue loan or unpaid fines above the threshold: "<member> cannot borrow: <n> overdue item(s) and <amount> TL unpaid fines." (BR-05, S1-Q29) <br>• Member at the limit: "<member> already has <n> items on loan (limit <k>)." (BR-02, S1-Q29) <br>• Another desk lent the same copy between preview and confirmation: "Copy was just lent by another desk." (UR-09, S1-Q26) <br>• The member borrows at two desks with one free slot: only one loan succeeds; the other desk gets the limit message (UR-09, S1-Q27) |

### 9.2 FS-02 — Record the return of a copy
| Field | Description |
|---|---|
| Function | Record a return (UR-02) |
| Description | A librarian records that a loaned copy has come back. The system closes the loan, calculates a fine if it was overdue and decides where the copy goes next. |
| Inputs | Copy barcode. |
| Source | A signed-in librarian at a desk (UR-08). Time comes from the system clock. |
| Pre-conditions | The user is signed in as a librarian. The copy is LOANED. The member may be inactive: inactive members can still return (BR-06). |
| Action | 1. Close the active loan with the return time. 2. If the loan was overdue, calculate the fine (BR-11) and record it as unpaid. 3. Allocate the copy with decision table DT-01 (§10): the earliest eligible WAITING reservation gets it, with a hold until set-aside time + hold window (BR-09, BR-14); otherwise the copy becomes AVAILABLE. |
| Outputs | A confirmation with the title and barcode; the fine amount if one was calculated; where the copy goes next (hold shelf or open shelf), so the librarian can place it. |
| Post-conditions | The loan is RETURNED with its return time. The member's overdue block for this loan is lifted; a new unpaid fine blocks until cleared (BR-05). The copy is RESERVED with one READY reservation, or AVAILABLE. Skipped waiters keep their place (BR-09). |
| Error outcomes | • Copy not LOANED (AVAILABLE, RESERVED or WITHDRAWN): "This copy is not on loan and cannot be returned." and nothing changes (BR-08, S1-Q22) <br>• Unknown barcode: "No copy with barcode <barcode>." and nothing changes (**team assumption**, as in FS-01) <br>• The same copy returned at two desks at once: one return succeeds; the other desk gets the BR-08 message (**team assumption**, follows UR-09) <br>• Two copies of the title returned at once: each goes to a different eligible waiter; with one eligible waiter the second copy becomes AVAILABLE (BR-10, S1-Q28) |

## 10. Decision table (min. 1)

### DT-01 — Who gets a returned copy (BR-09, BR-10, BR-14; LIB-34)
Applied to the title's WAITING reservations in queue order (reservation time, then the order they were stored for equal times), one waiter at a time, until one gets the copy. `–` = does not matter.

| Conditions | R1 | R2 | R3 | R4 | R5 | R6 | R7 |
|---|---|---|---|---|---|---|---|
| A waiting reservation is left to check | N | Y | Y | Y | Y | Y | Y |
| Its member is active (BR-06) | – | N | Y | Y | Y | Y | Y |
| Its member has no overdue loan or unpaid fine (BR-05) | – | – | N | Y | Y | Y | Y |
| Its member is below the borrowing limit (BR-02) | – | – | – | N | Y | Y | Y |
| Its member does not already have the title on loan (BR-12) | – | – | – | – | N | Y | Y |
| The copy is set aside on a day inside an exam period | – | – | – | – | – | N | Y |
| **Actions** | | | | | | | |
| Reservation becomes READY, copy becomes RESERVED | | | | | | X | X |
| Hold until = set-aside moment + 3 days | | | | | | X | |
| Hold until = set-aside moment + 48 hours | | | | | | | X |
| Skip: stays WAITING with its place; check the next waiter | | X | X | X | X | | |
| Copy becomes AVAILABLE | X | | | | | | |

A READY reservation no longer waits, so a second copy returned at the same moment goes to the next eligible waiter (BR-10). Only the member whose READY reservation holds the copy can borrow it; that loan fulfils the reservation. Unpaid fines are not implemented yet (LIB-61 to LIB-64). R5 (title already on loan) is not named in BR-09; it follows BR-12, which refuses a reservation by a member who has the title on loan (PR #20 review). **Working assumption:** such a waiter is skipped and keeps their place rather than losing the reservation; confirm with the client in session 2 (LIB-56). Tests: `ReturnAllocationIT`, `HoldWindowPolicyTest`.

## 11. Scenarios (min. 3) and acceptance criteria
Synthetic data only. Dates are in Europe/Istanbul; none of the days used is an official holiday and none is in an exam period. Borrowing limit 3 for every member (BR-02).

### SC-01 — Lend a copy while another desk tries to lend it too (FS-01)
| Part | Description |
|---|---|
| Initial conditions | Title *Software Engineering* has copy C1 (AVAILABLE). Member M1 (UNDERGRADUATE, active) has 2 active loans, none overdue, no unpaid fine. Member M2 (GRADUATE, active) has no loans. Librarians at desks D1 and D2. Time: Tuesday 2026-12-08, 10:00. |
| Normal flow | 1. At D1 the librarian enters C1 and M1. 2. The preview shows M1's name, UNDERGRADUATE, loans 2 of 3, fine balance 0 TL, the title, C1, AVAILABLE and the due date Tuesday 2026-12-22. 3. The librarian presses Enter. 4. The system confirms the loan. |
| Exceptions | • If M1 already had 3 active loans, step 3 is refused with "M1 already has 3 items on loan (limit 3)." <br>• If M1 had an overdue loan, step 3 is refused with the BR-05 message. <br>• If C1 were on the hold shelf for another member until 2026-12-10, it is refused with "This copy is held for another member until <date>." |
| Concurrent activities | While D1 is at step 2, the librarian at D2 enters C1 and M2 and sees a preview too. D1 confirms first. When D2 confirms, it gets "Copy was just lent by another desk." |
| Final state | C1 is LOANED to M1, due 2026-12-22 at 23:59:59. M1 has 3 active loans. M2 has none. Exactly one loan exists for C1. |

**Acceptance criteria:** exactly one ACTIVE loan for C1, owned by M1 with the due date above; D2's attempt is refused with the S1-Q26 message and creates nothing; in each exception case nothing changes.

### SC-02 — Two copies of a reserved title come back at the same time (FS-02, DT-01)
| Part | Description |
|---|---|
| Initial conditions | Title *Database Systems* has copies C2 (LOANED to M1) and C3 (LOANED to M2), both due after today. WAITING reservations in queue order: M3 (2026-12-01), M4 (2026-12-02), M5 (2026-12-03). M3 is active with no overdue loan or unpaid fine but has 3 active loans (at the limit). M4 (GRADUATE) and M5 are active, below the limit, with no overdue loan or unpaid fine and do not have the title on loan. Time: Tuesday 2026-12-08, 11:00. |
| Normal flow | 1. At D1 the librarian returns C2; at D2 another librarian returns C3 at the same moment. 2. For each return the loan is closed; neither was overdue, so no fine. 3. M3 is skipped (at the limit) and keeps first place. 4. One copy goes to M4 and the other to M5, each READY with a hold until Friday 2026-12-11, 11:00 (72 h, BR-14). 5. Each desk is told that its copy goes to the hold shelf. |
| Exceptions | • If M5 had an overdue loan, M5 is skipped as well and the second copy becomes AVAILABLE (S1-Q28). <br>• If a librarian scans C2 again after it was returned, it is refused with "This copy is not on loan and cannot be returned." |
| Concurrent activities | The two returns run at the same time. M4 never receives both copies (BR-10). |
| Final state | Loans for C2 and C3 are RETURNED. C2 and C3 are RESERVED. M4 and M5 each have one READY reservation with a hold until 2026-12-11 11:00. M3 is still WAITING, first in the queue. |

**Acceptance criteria:** M4 and M5 each hold exactly one of the two copies; M3 keeps place 1; no reservation holds two copies; with M5 ineligible, one copy is AVAILABLE.

### SC-03 — A hold is collected, another runs out (FS-01, BR-14, BR-15)
| Part | Description |
|---|---|
| Initial conditions | The final state of SC-02. On 2026-12-09, M3 returns one loan and now has 2 active loans. Member M6 has no reservation for the title. |
| Normal flow | 1. Thursday 2026-12-10, 15:00: M4 comes to the desk. The librarian enters C2 and M4 and confirms. 2. A loan is created for M4, due Thursday 2026-12-24, and M4's reservation is FULFILLED. |
| Exceptions | • 2026-12-10: M6 asks for C3 at the desk. Lending C3 to M6 is refused with "This copy is held for another member until <date>." <br>• M5 does not come. After Friday 2026-12-11, 11:00 the hold has expired: M5's reservation is removed and M5 must reserve again (BR-15). C3 goes to the next eligible waiter, M3, with a new hold of 72 h from that moment. At 11:00 exactly the hold is still valid (BR-14). Expiry runs as a scheduled check (LIB-37), so in practice it happens at the first run after 11:00, at most one interval (5 minutes) later; the new hold for M3 is counted from that run. |
| Concurrent activities | None beyond SC-01 and SC-02. |
| Final state | C2 is LOANED to M4. M4's reservation is FULFILLED, M5's removed. C3 is RESERVED for M3 (READY). M6 has nothing. |

**Acceptance criteria:** only the member with the READY reservation can borrow the held copy; the loan fulfils that reservation; an uncollected hold is removed after its deadline (not at it), and the copy goes to the next eligible waiter.

## 12. Interfaces, models and assumptions
Links to `docs/uml/`, `docs/adr/`. Assumptions and open questions:
| ID | Assumption / open question | Raised | Status |
|---|---|---|---|
| OQ-01 … OQ-06 | Library-use-only items, category limits, fine tariff, blocking threshold, exam periods: see the [session 1 record](client-sessions/session-1-2026-12-01.md) §11 | 2026-12-01 | Open (OQ-04 resolved in S1-Q11) |
| OQ-07 | At what moment on the due day does a loan become overdue: at the time of day it was lent, or at the end of the due day? Affects BR-05 and BR-11 | 2026-12-02, PR #8 review | Working assumption: due at the end of the due day, 23:59:59 Europe/Istanbul, so a member is not overdue on the due day itself; implemented in LIB-29 (PR #8). Confirm with the client in session 2 (LIB-56) |
| Q9 | Are fine days counted as calendar days or opening days? | Document analysis §5 and §8 | Open; ask in LIB-56. Working assumption (LIB-61, PR #28): calendar days, Sundays and holidays included (`FinePolicyTest.lateDaysAreCountedByCalendarDateInLibraryTime`) |
| OQ-08 | What is the rank order of the four member categories for a person with two statuses (BR-07)? | 2026-12-06, review V-04 | Open; ask in LIB-56 |
| OQ-09 | Exact refusal message when a librarian tries to lend a WITHDRAWN copy (S1-Q29) | 2026-12-06, review V-09 | Open; ask in LIB-56 |
| OQ-10 | How are part days counted for fines: does one hour past the due moment or the grace period count as a full day? (with Q9) | 2026-12-06, review V-14 | Open; ask in LIB-56. Working assumption (LIB-61, PR #28): every calendar day after the due day counts in full from 00:00 Europe/Istanbul, so any moment on that day counts the whole day |
| OQ-11 | Who maintains the list of official holidays (BR-04, BR-20)? | 2026-12-06, review V-10 | Open; ask in LIB-56 |
| OQ-12 | Exact refusal messages when a reservation is refused under BR-12 (S1-Q29), and when it is refused under BR-05 because of an overdue loan or unpaid fines | 2026-12-06, review V-15; BR-05 part 2026-12-08, Yağız Gökay's review of LIB-64 | Open; ask in LIB-56. Working assumption for BR-05 (team wording, not from the client): "Member <member> cannot reserve: has an overdue loan" and "Member <member> cannot reserve: has unpaid fines" |
| OQ-13 | When a held copy is released or passed to another member, how is the librarian told to move or relabel it on the hold shelf? New need, not in session 1 | 2026-12-06, review V-17 | Open; ask in LIB-56 |
| OQ-14 | Exact refusal messages when clearing a fine is refused (UR-07, UR-08) | 2026-12-09, LIB-63 | Open; ask in LIB-56. Working assumption (team wording, not from the client): "Only a librarian can clear a fine." and "This fine is already cleared."; the desk page (LIB-74) adds "No fine with id N." for an unknown fine |
| SH-01, SH-02 | Independent reviewer; University IT hosting and the 99.5 % availability: see [stakeholders](../stakeholders.md) §4 | 2026-11-30 | SH-01 answered (review below, §14); SH-02 open, ask in LIB-56 |

**Ambiguous or conflicting statements and their resolution**

| ID | Statement | Problem | Resolution | Source |
|---|---|---|---|---|
| AM-01 | Regulation: hold pickup within "three days" (D2 Art. 6c) | Calendar or working days? The same directive uses "3 working days" elsewhere | 3 days normally; 2 **calendar** days (48 h) in exam periods, still valid at the deadline (BR-14). Whether the normal 3 days follow the same rule is part of OQ-06 | DA ambiguity 1; S1-Q18 |
| AM-02 | Regulation: hold window counted from "the date notified" | No e-mail in this release | Counted from the moment the copy is set aside (BR-14) | DA ambiguity 2; S1-Q18, S1-Q20 |
| AM-03 | Regulation: reservations limited to the borrowing limit (D2 Art. 6d) | Unclear whether loans and reservations are counted together | Fixed ceiling of 5 open reservations, independent of loans (BR-13) | DA ambiguity 3; S1-Q15 |
| AM-04 | Regulation and client on loan periods | Regulation 10 / 15 / 30 days, client 14 / 30 days | Client's values: the library's own decision (BR-03) | DA F6; S1-Q10 |
| AM-05 | "Serve reservations in order" | Regulations say nothing about a first waiter who cannot borrow | Skip ineligible members; they keep their place (BR-09) | DA ambiguity 4; S1-Q17 |

## 13. Traceability matrix
Each user requirement with the system requirements and business rules that refine it, the automated tests that check it today and its status on `main`. Test names are classes in `src/test/java`; AT-01–AT-04 are the acceptance scenarios in `CirculationAcceptanceIT` (Given/When/Then over the real pages, LIB-49). Release: no release is tagged yet; the first release tag (LIB-45) fills this column.

**Keeping it current:** the pull request of every implemented story and of every requirement change updates the affected rows (tests, status, release) in the same change, as the Definition of Done requires ("SRS, traceability"). The pull request template asks for it.

| UR | SR / BR | Tests | Release | Status |
|---|---|---|---|---|
| UR-01 Lend after a preview | SR-01, SR-02, SR-03, SR-04, SR-05, SR-17; BR-01–BR-07, BR-20 | Unit: `CopyLendingTest`, `LoanPeriodPolicyTest`. Integration: `LoanServiceIT`, `DeskOperationsIT`, `ReturnAllocationIT` (held copy), `UnpaidFineBlockIT`, `UnpaidFineThresholdIT`. Configuration: `LoanPeriodPolicyConfigIT`. Page: `DeskPageIT`. Acceptance: AT-01, AT-02, AT-03 | – | Partly implemented. Open: refusal text for a WITHDRAWN copy (OQ-09, LIB-67); higher category for two statuses (BR-07, OQ-08); shipped-configuration test of the borrowing limit (SR-17) |
| UR-02 Return, then hold or shelf | SR-06, SR-07, SR-08; BR-08, BR-09, BR-10, BR-14 | Unit: `CopyReturnTest`, `ReservationHoldTest`, `HoldWindowPolicyTest`. Integration: `LoanServiceIT`, `ReturnAllocationIT`, `DeskOperationsIT`, `LoanRepositoryIT`. Configuration: `HoldWindowPolicyConfigIT`. Page: `DeskPageIT`, `HoldShelfPageIT` (the hold shelf list for librarians, LIB-41). Acceptance: AT-01, AT-02 | – | Implemented. The librarian sees the copies on the hold shelf with barcode, title, member and pickup deadline, soonest first (LIB-41). Open: test that a librarian can record the return of an inactive member's copy (SR-05) |
| UR-03 Search with availability | SR-12, SR-13; BR-19 | Integration: `CatalogueServiceIT`. Page: `CataloguePageIT` | – | Implemented: catalogue page at `/catalogue` for members and librarians, with available out of total and the earliest due date (LIB-70) |
| UR-04 Reserve, see place, cancel | SR-08, SR-09, SR-10, SR-11; BR-12–BR-16 | Unit: `ReservationHoldTest`, `HoldWindowPolicyTest`. Integration: `ReservationServiceIT`, `ReservationCancelIT`, `ReservationRepositoryIT`, `ReturnAllocationIT`, `HoldExpiryIT`, `HoldExpiryJobIT`. Concurrency: `ConcurrentReservationIT` (LIB-66). Page: `ReservationCancelPageIT`, `CatalogueReservePageIT` (LIB-71), `MyReservationsPageIT` (own reservations with place in the queue and a Cancel button, LIB-72). Acceptance: AT-02 (hold and collection) | – | Implemented: reserving, queue position and hold expiry in the service layer. Cancelling (SR-11) by the member and the librarian (LIB-36). Reserving from the catalogue page and seeing the queue position (LIB-71). The member sees their reservations and cancels from their own page (LIB-72) |
| UR-05 Member sees own loans and reservations | SR-13; BR-14, BR-19; Overdue (§3, OQ-07) | Integration: `MemberLoanServiceIT`, `MemberReservationServiceIT`. Page: `MyLoansPageIT`, `MyReservationsPageIT` | – | Implemented: own loans with due dates and overdue marking (LIB-32); own open reservations with status, place in the queue while waiting and pickup deadline when ready (LIB-72) |
| UR-06 Withdraw a copy with a reason | SR-16; BR-17, BR-18 | Unit: `CopyWithdrawalTest`. Integration: `WithdrawalServiceIT`. Concurrency: `ConcurrentWithdrawalIT` (LIB-66). Page: `WithdrawPageIT` | – | Implemented (LIB-40): withdraw an AVAILABLE copy with a reason at the desk; the last copy's withdrawal cancels waiting reservations (title withdrawn) |
| UR-07 Fines | SR-04, SR-17, SR-18; BR-05, BR-11, BR-20 | Unit: `FinePolicyTest`. Integration: `OverdueFineIT`, `DeskOperationsIT` (fine on a late return). Configuration: `FinePolicyConfigIT`, `UnpaidFineBlockPolicyConfigIT`. Integration: `MemberFineServiceIT`, `UnpaidFineBlockIT`, `UnpaidFineThresholdIT` (block on unpaid fines above the threshold, LIB-64), `FineClearingIT` (clearing, LIB-63), `DeskFineServiceIT` (desk list and preview, LIB-74). Page: `DeskPageIT` (fine shown on a late return), `MyFinesPageIT` (member's own fines, total and desk-payment note; total in the librarian's loan preview), `DeskFinesPageIT` (clearing at the desk with preview and confirmation, LIB-74) | – | Partly implemented: fine calculated and recorded on return; balance shown to the member and the librarian (LIB-62); unpaid fines above the threshold block borrowing and reserving (LIB-64). Clearing after payment, which lifts the block, implemented in the service (`FineClearingIT`, LIB-63) and on the desk page with preview and confirmation (`DeskFinesPageIT`, LIB-74) |
| UR-08 Librarian-only actions, own data only | SR-13, SR-14; BR-19 | Integration: `SignInIT`, `SeedDataIT.theSeededLibrarianOpensTheDeskAndASeededStudentDoesNot`, `CatalogueServiceIT.searchResultsNeverCarryWhoHoldsACopy`. Page: `DeskPageIT.aMemberCannotLendOrReturnAtTheDesk`, `WithdrawPageIT.aMemberCannotWithdrawACopy`, `DeskFinesPageIT.aMemberCannotLookUpPreviewOrClearFines`, `MyLoansPageIT.aMemberCannotSeeAnotherMembersLoansEvenByNamingThemInTheRequest`, `MyReservationsPageIT.anotherMembersReservationsAreNeverShown`. Acceptance: AT-01–AT-03 (librarian signs in), AT-04 | – | Implemented: sign-in and librarian-only desk. Clearing fines is refused in the service to non-librarians (`FineClearingIT`, LIB-63) and the desk page for clearing is librarian-only (`DeskFinesPageIT`, LIB-74). Members see only their own reservations (LIB-72) |
| UR-09 Same rules at all desks at the same time | SR-15; BR-10 | Concurrency: `ConcurrentLoanIT` (same copy, borrowing limit), `ConcurrentReturnIT` (one copy returned at two desks), `ReturnAfterRelendIT` (return after the copy was lent again), `ConcurrentReservationIT` (two reservations for one member), `ConcurrentWithdrawalIT` (withdrawals with another withdrawal or a reservation), `ReserveDuringReturnIT` (a reservation while the last copy is returned). Integration: `ReturnAllocationIT.twoCopiesReturnedAtTheSameTimeGoToTwoDifferentWaiters` (two returns one after the other) | – | Partly implemented: parallel loans; one copy returned at two desks at once, competing reservations and withdrawals with one lock order (LIB-66, ADR-001). Open: two different copies returned in parallel (only tested one after the other) |

## 14. Validation record
Review of SRS v0.2.3 on 2026-12-06 by Darya Leven, an agreed role-player from outside the team, with the course's validation categories. The findings as received and how the review was done: [review record](../reviews/LIB-24-srs-review.md). Accepted items are applied in v0.3; questions for the client go to session 2 (LIB-56).

| ID | Issue (validity / consistency / completeness / realism / verifiability / comprehensibility / traceability) | Raised by | Decision |
|---|---|---|---|
| V-01 | Completeness — §1.2 omits fine calculation and desk clearance | Darya Leven | Accepted: added to §1.2 |
| V-02 | Consistency — §3 Overdue: 23:59:59 leaves a boundary second | Darya Leven | Accepted: reworded as overdue at any moment after 23:59:59.000 (from 00:00:00 in whole seconds). No rule change; the code stores the due moment as 23:59:59.000 and treats anything later as overdue |
| V-03 | Comprehensibility — §3 Hold window, BR-14: "3 days" can mean 72 h or the end of the third day | Darya Leven | Accepted: 72 h from the set-aside moment, still a working assumption (OQ-06) |
| V-04 | Completeness — BR-07: rank order of categories not defined | Darya Leven | Ask the client: OQ-08 (LIB-56) |
| V-05 | Traceability — UR-01, BR-01: add S1-Q04 and DA-03 | Darya Leven | Rejected: UR-01 already cites S1-Q04 and DA-03; librarian-only lending is UR-08 (S1-Q04) |
| V-06 | Consistency — UR-05 omits the fine balance (S1-Q04) | Darya Leven | Accepted: UR-05 points to UR-07 |
| V-07 | Traceability — BR-17: outdated and other are not in DA-14 | Darya Leven | Accepted: noted in the BR-17 rationale |
| V-08 | Verifiability — UR-07, BR-11: tariff values only in the session record | Darya Leven | Accepted: OQ-03 tariff added to BR-11 as a working assumption |
| V-09 | Completeness — BR-01: no refusal message for a WITHDRAWN copy | Darya Leven | Ask the client: OQ-09 (S1-Q29, LIB-56) |
| V-10 | Completeness — BR-04: official holidays not configurable; no owner | Darya Leven | Accepted: holidays added to BR-20. Owner: ask the client, OQ-11 (LIB-56) |
| V-11 | Consistency — BR-05 ignores the blocking threshold (S1-Q11, OQ-05) | Darya Leven | Accepted: BR-05 reworded with the configured threshold (0 TL, OQ-05) |
| V-12 | Consistency — BR-05, BR-11: is a member blocked by the fine created on return? | Darya Leven | Accepted: BR-05 states that the overdue block lifts and the fine block applies until the fine is cleared |
| V-13 | Consistency — BR-09 vs DT-01 R5 (title already on loan) | Darya Leven | Accepted: added to BR-09 as a working assumption (LIB-56) |
| V-14 | Verifiability, completeness — BR-11: rounding of part days | Darya Leven | Ask the client: OQ-10, with Q9 (LIB-56); affects LIB-61 |
| V-15 | Consistency — BR-12: does "reserved" cover READY; no refusal message | Darya Leven | Accepted: covers WAITING and READY. Message: ask the client, OQ-12 (LIB-56) |
| V-16 | Completeness — BR-14, BR-15: how hold expiry is triggered | Darya Leven | Resolved in LIB-37: scheduled check, interval in configuration (SR-09, v0.5.6) |
| V-17 | Completeness — BR-15, BR-16: flagging a released copy on the hold shelf | Darya Leven | Ask the client: new need, OQ-13 (LIB-56) |
| V-18 | Completeness — BR-18: interplay with a held copy | Darya Leven | Accepted: BR-18 rationale points to BR-17 and BR-16 |
| V-19 | Completeness — BR-20 omits the threshold, max reservations and holidays | Darya Leven | Partly accepted: threshold and holidays added. Rejected for max reservations: BR-13 is fixed on purpose (S1-Q15) |
| V-20 | Completeness — §6–§9, §11, §13, §14 are empty templates | Darya Leven | Accepted: each section names its work item (LIB-22, LIB-55, LIB-25); §14 is this record |
| V-21 | Consistency — §12 does not reference SH-01, SH-02 | Darya Leven | Accepted: added to §12 |
| V-22 | Traceability — Q9 cited only as document analysis §5 | Darya Leven | Accepted: cited as §5 and §8 |

## 15. Change history
| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-11-30 | İbrahim Yağız Gökay | Initial skeleton |
| 0.2 | 2026-12-02 | İsmet Özkan | First baseline (LIB-21): scope, glossary, UR-01–UR-09, BR-01–BR-20, open questions and resolved ambiguities from client session 1 and the document analysis |
| 0.2.1 | 2026-12-03 | İsmet Özkan | OQ-07 recorded as a working assumption (end of the due day, implemented in PR #8) in §3 and §12; no requirement or business rule changed, so no change request |
| 0.2.2 | 2026-12-06 | İsmet Özkan | §10 decision table DT-01 for allocating a returned copy (LIB-34), built from BR-02, BR-05, BR-06, BR-09, BR-10 and BR-14; no rule changed, so no change request |
| 0.2.3 | 2026-12-06 | İsmet Özkan | DT-01: waiter who already has the title on loan is skipped (R5, follows BR-12; working assumption to confirm in LIB-56), from the PR #20 review; no rule changed, so no change request |
| 0.3 | 2026-12-06 | İsmet Özkan | Independent review (LIB-24): §14 validation record V-01–V-22; wording of BR-05, BR-09, BR-11, BR-12, BR-14, BR-17, BR-18, BR-20 and UR-05 clarified (change request CR-01); §1.2, §3 Overdue and Hold window clarified; OQ-08–OQ-13 and SH-01/SH-02 added to §12; empty sections name their work item |
| 0.4 | 2026-12-06 | Emir Furkan Oymak | System requirements SR-01–SR-18 (§6), measurable NFR-01–NFR-06 from S1-Q31–S1-Q35 (§7) and organizational requirements OR-01–OR-10 (§8) (LIB-22); derived from the URs and BRs of v0.3, no rule changed, so no change request; SR-09 names LIB-37 for the expiry trigger (review V-16) |
| 0.5 | 2026-12-06 | İsmet Özkan | SRS v1 part 2 (LIB-55): §9 form-based specifications FS-01 (lend) and FS-02 (return), §11 scenarios SC-01–SC-03; §10 DT-01 already covers the decision table. No requirement or business rule changed, so no change request |
| 0.5.1 | 2026-12-06 | Emir Furkan Oymak | PR #24 review notes: SR-01–SR-18 show version 0.4, the version that added them; NFR-01 workload uses the client's numbers from S1-Q31 (2–4 librarians and up to 40 members) instead of 40 users in total; no rule changed, so no change request |
| 0.5.2 | 2026-12-06 | İbrahim Yağız Gökay | SR-17 and SR-18 verification column names the LIB-61 tests (`FinePolicyTest`, `OverdueFineIT`, `FinePolicyConfigIT`, PR #28); §12 Q9 and OQ-10 record the LIB-61 working assumption for counting late days, still open for the client (LIB-56); no requirement or business rule changed, so no change request |
| 0.5.3 | 2026-12-06 | İbrahim Yağız Gökay | SR-15 verification column names `ConcurrentLoanIT` and ADR-001 (LIB-31); no requirement or business rule changed, so no change request |
| 0.5.4 | 2026-12-06 | İbrahim Yağız Gökay | LIB-39 desk page: SR-01 and SR-04 verification columns updated (held-copy and overdue refusal texts now implemented, `DeskPageIT`); FS-01 and FS-02 give the text of the team-assumption refusal for an unknown barcode or username; no requirement or business rule changed, so no change request |
| 0.5.5 | 2026-12-08 | İsmet Özkan | §13 traceability matrix: first rows link the LIB-49 acceptance tests AT-01–AT-04 to UR-01, UR-02, UR-04 and UR-08; no requirement or business rule changed, so no change request |
| 0.5.6 | 2026-12-08 | İbrahim Yağız Gökay | LIB-37 hold expiry: SR-09 records the design decision (scheduled check every `library.hold-expiry.interval`, expired reservations kept as EXPIRED) and names its tests; V-16 resolved; scenario exception updated for the scheduled check; no requirement or business rule changed, so no change request |
| 0.5.7 | 2026-12-08 | İsmet Özkan | §13 traceability matrix completed for UR-01–UR-09 with their SRs and BRs, the automated tests on `main` and the status (LIB-25); no requirement or business rule changed, so no change request |
| 0.5.8 | 2026-12-08 | İsmet Özkan | LIB-32 own loans page: SR-13 verification and the §13 rows for UR-05 and UR-08 name `MemberLoanServiceIT` and `MyLoansPageIT`; UR-05 partly implemented (own reservations still open); no requirement or business rule changed, so no change request |
| 0.5.9 | 2026-12-08 | İsmet Özkan | LIB-36 cancelling a reservation: SR-11 verification names `ReservationCancelIT` and `ReservationCancelPageIT`; §13 UR-04 row updated; no requirement or business rule changed, so no change request |
| 0.5.10 | 2026-12-08 | İsmet Özkan | LIB-40 withdrawing a copy: SR-16 verification names `CopyWithdrawalTest`, `WithdrawalServiceIT` and `WithdrawPageIT`, and records that the refusal wording is a team assumption; §13 rows for UR-06 and UR-08 updated; no requirement or business rule changed, so no change request |
| 0.5.11 | 2026-12-08 | İsmet Özkan | LIB-62 fine balance: SR-13 and SR-18 verification and the §13 row for UR-07 name `MemberFineServiceIT` and `MyFinesPageIT`; UR-07 partly implemented (clearing still open, LIB-63); numbered after 0.5.9 (LIB-36) and 0.5.10 (LIB-40) on open branches; no requirement or business rule changed, so no change request |
| 0.5.12 | 2026-12-08 | Emir Furkan Oymak | LIB-64 review (Yağız Gökay): OQ-12 also covers the reservation refusal for an overdue loan or unpaid fines (BR-05), with the team's working wording; the loan refusal for both reasons keeps the client's wording from S1-Q29 (FS-01). SR-04 verification and the §13 rows for UR-01 and UR-07 name `UnpaidFineBlockIT` and `UnpaidFineThresholdIT`; the threshold is the configuration value `library.unpaid-fine-blocking-threshold` (0 TL, BR-20), checked by `UnpaidFineBlockPolicyConfigIT` (SR-17, PR #50 review); no requirement or business rule changed, so no change request |
| 0.5.13 | 2026-12-09 | Emir Furkan Oymak | LIB-63 clearing a fine: SR-14 and SR-18 verification and the §13 rows for UR-07 and UR-08 name `FineClearingIT`; OQ-14 records the team's working wording for the two clearing refusals; a desk page for clearing is still open; no requirement or business rule changed, so no change request |
| 0.5.14 | 2026-12-09 | İbrahim Yağız Gökay | LIB-74 clearing a fine at the desk: SR-14 and SR-18 verification and the section 13 rows for UR-07 and UR-08 name `DeskFineServiceIT` and `DeskFinesPageIT`; OQ-14 adds the team's working wording for an unknown fine; no requirement or business rule changed, so no change request |
| 0.5.15 | 2026-12-09 | İsmet Özkan | LIB-70 catalogue page: SR-12 and SR-13 verification and the §13 row for UR-03 name `CataloguePageIT`; UR-03 implemented; numbered as the next free version on main at merge time; no requirement or business rule changed, so no change request |
| 0.5.17 | 2026-12-09 | Emir Furkan Oymak | LIB-66 cycle 1: SR-15 verification and the §13 row for UR-09 name `ConcurrentReturnIT` (one copy returned at two desks at once, H2 and PostgreSQL 16) and `ReturnAfterRelendIT` (PR #54 review: a return does not repeat a loan that was returned and lent again meanwhile); the FS-02 team assumption for this case is now implemented; ADR-001 extended to returns with one lock order (member, then copy); numbered after 0.5.14 (LIB-74, PR #58), 0.5.15 (LIB-70, PR #56) and 0.5.16 (LIB-72, PR #57, open); no requirement or business rule changed, so no change request |
| 0.5.18 | 2026-12-09 | Emir Furkan Oymak | LIB-66 cycle 2: SR-10 verification and the §13 row for UR-04 name `ConcurrentReservationIT` (two reservations for one member at once, H2 and PostgreSQL 16); ADR-001 extended to reservations; numbered after 0.5.17 (LIB-66 cycle 1, PR #54); no requirement or business rule changed, so no change request |
| 0.5.19 | 2026-12-10 | İbrahim Yağız Gökay | LIB-71: SR-10 verification and the section 13 row for UR-04 name `CatalogueReservePageIT` (reserve a title from the catalogue page and see the queue position, H2 and PostgreSQL 16); the UR-04 status no longer lists reserving and seeing the place as open; 0.5.16 stays with LIB-72 (PR #57); no requirement or business rule changed, so no change request |
| 0.5.20 | 2026-12-10 | Emir Furkan Oymak | LIB-66 cycle 3: SR-16 verification and the §13 rows for UR-06 and UR-09 name `ConcurrentWithdrawalIT` (withdrawals at the same moment as another withdrawal or a reservation, H2 and PostgreSQL 16); the §13 row for UR-09 also names `ConcurrentReservationIT` and no longer lists competing reservations and withdrawals as open; ADR-001 extended to withdrawals with one lock order (member, item, copy, reservation rows last); numbered after 0.5.19 (LIB-71, PR #60); no requirement or business rule changed, so no change request |
| 0.5.21 | 2026-12-09 | İsmet Özkan | LIB-72 own reservations: SR-13 verification and the §13 rows for UR-04, UR-05 and UR-08 name `MemberReservationServiceIT` and `MyReservationsPageIT`; UR-04, UR-05 and UR-08 implemented; numbered as the next free version on main at merge time; no requirement or business rule changed, so no change request |
| 0.5.22 | 2026-12-10 | İbrahim Yağız Gökay | LIB-75: SR-15 verification and the section 13 row for UR-09 name `ReserveDuringReturnIT` (a reservation at the moment the last copy of the title is returned never stays WAITING while the copy is on the shelf, H2 and PostgreSQL 16); ADR-001 extended: a return also locks the title (member, item, copy); numbered after 0.5.21 (LIB-72, PR #57); no requirement or business rule changed, so no change request |
| 0.5.23 | 2026-12-10 | İsmet Özkan | LIB-41 hold shelf list: the §13 row for UR-02 names `HoldShelfPageIT` (READY reservations with copy barcode, title, member and pickup deadline, soonest first; expired holds not listed; librarians only); numbered as the next free version on main at merge time; no requirement or business rule changed, so no change request |

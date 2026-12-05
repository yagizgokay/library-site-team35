# Software Requirements Specification — Library Site

Version: 0.2.3 (first baseline 0.2 of 2026-12-02) · Owner: İsmet Özkan (requirements coordination) · Change history: §15 · Changes after the baseline: [change-log.md](change-log.md)

> Educational SRS adapted from Sommerville Ch. 4 / ISO/IEC/IEEE 29148 principles. Requirements evolve iteratively; update this file, do not copy it.

## 1. Introduction
### 1.1 Purpose
Requirements for a web system for the circulation desk of a university library (course topic 15). Version 0.2 is the first baseline (LIB-21): user requirements, business rules and glossary. System requirements, NFRs, form-based specifications and scenarios follow in SRS v1 (LIB-22, LIB-55).

Sources: client session 1 ([record](client-sessions/session-1-2026-12-01.md), answers cited as S1-Qxx) and the [document analysis](document-analysis.md) (DA-xx). The client is simulated; see [stakeholders](../stakeholders.md).

### 1.2 Product scope (problem, intended outcome)
Circulation rules are applied by hand today: unavailable copies are promised, reservation queues are unfair and two desks can act on the same copy at once. The system enforces the rules for loans, returns, reservations and withdrawals, gives librarians the reason for every refusal and shows members real availability and their queue position.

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
| Overdue | An active loan whose due date has passed (S1-Q11). Working assumption (OQ-07): the loan is due at the end of its due day, 23:59:59 library time (Europe/Istanbul), so it becomes overdue only after the due day has ended. |
| Reservation | A member's request for an item when no copy is available. It waits in the item's queue, ordered by reservation time, until a copy is set aside for it (S1-Q14, S1-Q16). |
| Hold | A returned copy set aside for the reservation at the head of the eligible queue. The member has the hold window to collect it (S1-Q18). |
| Hold window | 3 days normally, 2 calendar days (48 h) in exam periods, counted from the moment the copy is set aside (S1-Q18). In exam periods the hold is still valid exactly at the deadline; that the normal 3 days are calendar days under the same deadline rule is a working assumption (OQ-06). |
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
| UR-05 | A member shall be able to see their own loans with due dates and their reservations (with the pickup deadline when ready). | User / Functional | S1-Q04, S1-Q18, S1-Q20; DA-12 | Must | Agreed | 0.2 |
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
| BR-05 | A member with an overdue loan or an unpaid fine cannot borrow or reserve until the copy is returned and the fine cleared. | S1-Q11; DA-13 | Blocking threshold open (OQ-05); assumption: any unpaid fine blocks |
| BR-06 | An inactive member (left or graduated) cannot borrow or reserve, but can return copies and settle fines. | S1-Q12; DA-15 | |
| BR-07 | A person with two statuses is treated in the higher category. | S1-Q02; DA-07 | |
| **Returns** | | | |
| BR-08 | Only a LOANED copy can be returned. Otherwise the return is refused with "This copy is not on loan and cannot be returned." and nothing changes. | S1-Q22 | |
| BR-09 | A returned copy goes to the earliest waiting reservation by reservation time whose member is eligible; members at their limit, inactive or blocked are skipped and keep their place. With no eligible waiter the copy becomes AVAILABLE. | S1-Q16, S1-Q17; DA-09 | Fair queue (client priority 2) |
| BR-10 | When two copies of an item are returned at the same time, each goes to a different eligible waiter; one reservation never receives two copies. | S1-Q28 | |
| BR-11 | On return of an overdue copy the fine = (days overdue − grace period) × daily rate of the member's category, capped per item. | S1-Q11 | Tariff open (OQ-03); calendar or opening days open (DA ambiguity 5) |
| **Reservations** | | | |
| BR-12 | An item can be reserved only when no copy is AVAILABLE and at least one copy is not WITHDRAWN, and not by a member who already has it on loan or reserved. | S1-Q14; DA-08 | If a copy is on the shelf, the member borrows it at the desk |
| BR-13 | A member may have at most **5** open reservations (waiting or ready). | S1-Q15 | Fixed ceiling instead of the regulation's link to the borrowing limit (DA-11) |
| BR-14 | A hold lasts for the hold window: 3 days normally, 2 calendar days (48 h) in exam periods, counted from the moment the copy is set aside. In exam periods the hold is still valid at the deadline. The normal 3 days are counted as calendar days with the same deadline rule (**working assumption, OQ-06**). | S1-Q18 | Exam period dates and the unit of the normal window open (OQ-06) |
| BR-15 | A hold not collected by its deadline expires and its reservation is removed; the copy goes to the next eligible waiter or back to the shelf. The member must reserve again. | S1-Q19 | |
| BR-16 | A member can cancel their own waiting or ready reservation; a librarian can cancel any. Cancelling a ready reservation releases the copy as in BR-15. | S1-Q21 | |
| **Withdrawals** | | | |
| BR-17 | Only an AVAILABLE copy can be withdrawn, with a mandatory reason: lost, damaged, outdated or other. | S1-Q23, S1-Q24 | Inventory audits need the reason |
| BR-18 | When the last non-withdrawn copy of an item is withdrawn, all its waiting reservations are cancelled with the reason "title withdrawn". | S1-Q25 | |
| **General** | | | |
| BR-19 | A member never sees who holds a copy or who is ahead in the queue. | S1-Q05 | Privacy (KVKK) |
| BR-20 | Borrowing limits, loan periods, the hold window, exam periods, fine rates, grace periods and caps are configuration values, not fixed in the program. | S1-Q37 | The Board changes them regularly |

## 6. System requirements (min. 12)
For each: ID, statement ("The system shall …"), classification (user/system × functional/non-functional), source, rationale, priority, dependencies, status, version, verification method, exceptions/boundaries/error outcomes.

| ID | Statement | Class | Source | Rationale | Priority | Depends on | Status | Ver. | Verification |
|---|---|---|---|---|---|---|---|---|---|
| SR-01 | | System / Functional | | | | | Proposed | 0.1 | Unit test |

## 7. Non-functional requirements (min. 4, measurable)
| ID | Requirement | Measure | Threshold | Conditions (workload, data, environment / participants, tasks) | Verification |
|---|---|---|---|---|---|
| NFR-01 | | | | | |

## 8. Organizational / development requirements
(e.g. every change reviewed by a non-author; CI must pass before merge)

## 9. Form-based specifications (min. 2)
### 9.1 <Function>
| Field | Description |
|---|---|
| Function | |
| Description | |
| Inputs | |
| Source | |
| Pre-conditions | |
| Action | |
| Outputs | |
| Post-conditions | |
| Error outcomes | |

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
Initial conditions · normal flow · exceptions · concurrent activities · final state.

## 12. Interfaces, models and assumptions
Links to `docs/uml/`, `docs/adr/`. Assumptions and open questions:
| ID | Assumption / open question | Raised | Status |
|---|---|---|---|
| OQ-01 … OQ-06 | Library-use-only items, category limits, fine tariff, blocking threshold, exam periods: see the [session 1 record](client-sessions/session-1-2026-12-01.md) §11 | 2026-12-01 | Open (OQ-04 resolved in S1-Q11) |
| OQ-07 | At what moment on the due day does a loan become overdue: at the time of day it was lent, or at the end of the due day? Affects BR-05 and BR-11 | 2026-12-02, PR #8 review | Working assumption: due at the end of the due day, 23:59:59 Europe/Istanbul, so a member is not overdue on the due day itself; implemented in LIB-29 (PR #8). Confirm with the client in session 2 (LIB-56) |
| Q9 | Are fine days counted as calendar days or opening days? | Document analysis §5 | Open |

**Ambiguous or conflicting statements and their resolution**

| ID | Statement | Problem | Resolution | Source |
|---|---|---|---|---|
| AM-01 | Regulation: hold pickup within "three days" (D2 Art. 6c) | Calendar or working days? The same directive uses "3 working days" elsewhere | 3 days normally; 2 **calendar** days (48 h) in exam periods, still valid at the deadline (BR-14). Whether the normal 3 days follow the same rule is part of OQ-06 | DA ambiguity 1; S1-Q18 |
| AM-02 | Regulation: hold window counted from "the date notified" | No e-mail in this release | Counted from the moment the copy is set aside (BR-14) | DA ambiguity 2; S1-Q18, S1-Q20 |
| AM-03 | Regulation: reservations limited to the borrowing limit (D2 Art. 6d) | Unclear whether loans and reservations are counted together | Fixed ceiling of 5 open reservations, independent of loans (BR-13) | DA ambiguity 3; S1-Q15 |
| AM-04 | Regulation and client on loan periods | Regulation 10 / 15 / 30 days, client 14 / 30 days | Client's values: the library's own decision (BR-03) | DA F6; S1-Q10 |
| AM-05 | "Serve reservations in order" | Regulations say nothing about a first waiter who cannot borrow | Skip ineligible members; they keep their place (BR-09) | DA ambiguity 4; S1-Q17 |

## 13. Traceability matrix
| UR | SR / BR | Tests | Release | Status |
|---|---|---|---|---|

## 14. Validation record
| ID | Issue (validity / consistency / completeness / realism / verifiability / comprehensibility) | Raised by | Decision |
|---|---|---|---|

## 15. Change history
| Version | Date | Author | Change |
|---|---|---|---|
| 0.1 | 2026-11-30 | İbrahim Yağız Gökay | Initial skeleton |
| 0.2 | 2026-12-02 | İsmet Özkan | First baseline (LIB-21): scope, glossary, UR-01–UR-09, BR-01–BR-20, open questions and resolved ambiguities from client session 1 and the document analysis |
| 0.2.1 | 2026-12-03 | İsmet Özkan | OQ-07 recorded as a working assumption (end of the due day, implemented in PR #8) in §3 and §12; no requirement or business rule changed, so no change request |
| 0.2.2 | 2026-12-06 | İsmet Özkan | §10 decision table DT-01 for allocating a returned copy (LIB-34), built from BR-02, BR-05, BR-06, BR-09, BR-10 and BR-14; no rule changed, so no change request |
| 0.2.3 | 2026-12-06 | İsmet Özkan | DT-01: waiter who already has the title on loan is skipped (R5, follows BR-12; working assumption to confirm in LIB-56), from the PR #20 review; no rule changed, so no change request |

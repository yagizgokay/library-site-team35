# Client acceptance review — guide and checklist

| | |
|---|---|
| Work item | LIB-59 |
| Purpose | The client (role-player) checks the release candidate against the acceptance criteria of the implemented stories and gives the acceptance decision before the week 6 delivery |
| Planned duration | 40 minutes |
| Date / time | _to be filled on the day_ |
| Format | _state exactly what happens: face-to-face, online call, or written role-play_ |
| Client role | Selin Aydın, Head of Circulation (simulated), played by: _name_ |
| Facilitator (runs the release candidate) | _name_ |
| Note-taker | _name_ |
| Release candidate | `main` at commit _sha_ (fill in on the day; the release tag is made after acceptance, LIB-54) |

This guide is prepared **before** the session. The record of what actually happened goes into a separate file, `acceptance-review-YYYY-MM-DD.md`, made from [TEMPLATE.md](TEMPLATE.md), with the filled checklist below. Only what the client actually said and decided is recorded; an empty result stays empty.

## Before the session

- Start the release candidate with Docker Compose and the seed data on a **fresh** database ([setup guide](../../setup-guide.md)). Check that `librarian1` and the member accounts can sign in.
- After the app has started, load [session-2-demo-data.sql](session-2-demo-data.sql) (the command is at the top of the file). It gives `student1` three loans (at the limit) and `student2` one loan of SEED-0011 that is 6 days overdue.
- Load **only** this file. Do not also load `nfr-03-task-data.sql`: each file checks for its own starting state, and together they fail (tried on 2026-12-11).
- Open the last green CI run of the release candidate in a second tab; it is shown for the items that cannot be checked by hand (part 4).
- The steps below depend on each other: do them in order. The expected results were tried on a fresh environment on 2026-12-11 (reservation, both refusals, the late return with a 50.00 TL fine and the hold shelf entry).

## Session plan

| Part | Topic | Minutes |
|---|---|---|
| 1 | Opening: what is in the release candidate, what is not (part 5) | 3 |
| 2 | Member tasks (A-01 to A-06) | 8 |
| 3 | Librarian tasks (A-07 to A-17) | 17 |
| 4 | Items checked by automated tests (A-18) | 4 |
| 5 | Known limitations and deferred items | 3 |
| 6 | Usability feedback, defects and the acceptance decision | 5 |

## Acceptance checklist

The client does each step; the facilitator only helps when the client is stuck. Result: **Accepted**, **Not accepted** (record the defect) or **Not checked** (say why).

### Member

| ID | Stories | Step | Expected | Result | Client's comment |
|---|---|---|---|---|---|
| A-01 | LIB-38, LIB-32 | Sign in as `student1`, open My loans | Three loans with title, barcode and due date; nothing of other members | | |
| A-02 | LIB-38 | As `student1`, open `/librarian/desk` in the address bar | Access refused; no desk functions | | |
| A-03 | LIB-27, LIB-70, LIB-77 | Open the Catalogue, then search "Database" | All six titles listed with available out of total copies; the search keeps only Synthetic Database Systems. (Paging starts above 20 titles; the seed has 6, so Previous/Next do not appear) | | |
| A-04 | LIB-79 | Open Synthetic Discrete Mathematics | Its copy SEED-0011 is shown as on loan with the day it is due back; no member is named | | |
| A-05 | LIB-35, LIB-71, LIB-72 | Sign in as `graduate1`, reserve Synthetic Discrete Mathematics, open My loans | "You are number 1 in the queue for Synthetic Discrete Mathematics."; the Reservations section lists it as waiting with the place in the queue | | |
| A-06 | LIB-35, LIB-36, LIB-76 | Sign in as `academic1`, reserve Synthetic Discrete Mathematics (number 2), then cancel it in the Reservations section of My loans. Then look at Synthetic Software Engineering in the catalogue and on its title page | Cancel removes the reservation and `graduate1` stays number 1. Software Engineering offers no Reserve button, because a copy is on the shelf (SR-10) | | |

### Librarian (sign in as `librarian1`)

| ID | Stories | Step | Expected | Result | Client's comment |
|---|---|---|---|---|---|
| A-07 | LIB-30, LIB-39 | Lend SEED-0002 to `student1` | The preview refuses: student1 already has 3 items on loan (limit 3); nothing changes | | |
| A-08 | LIB-29, LIB-39 | Lend SEED-0002 to `student2` | The preview refuses: student2 cannot borrow with 1 overdue item | | |
| A-09 | LIB-78 | Open Active loans | All four loans; student2's overdue loan comes first, marked "Overdue" | | |
| A-10 | LIB-33, LIB-34, LIB-61 | Record the return of SEED-0011 | "Returned Synthetic Discrete Mathematics (SEED-0011). Fine: 50.00 TL, unpaid."; the copy is put on the hold shelf for `graduate1` | | |
| A-11 | LIB-41, LIB-72 | Open the Hold shelf; then, as `graduate1`, open My loans | SEED-0011 for Synthetic Graduate One with its pickup deadline; graduate1's Reservations section shows it as ready with the same deadline | | |
| A-12 | LIB-62 | As `student2`, open My loans | The Unpaid fines section shows 50.00 TL for SEED-0011; no payment form | | |
| A-13 | LIB-64 | As `librarian1`, lend SEED-0002 to `student2` again | The preview refuses because of 50.00 TL unpaid fines | | |
| A-14 | LIB-63, LIB-74, LIB-29, LIB-68 | Clear a fine: show student2's unpaid fines, check the preview and confirm. Then lend SEED-0002 to `student2` and reload the receipt page | The fine is cleared; the loan now goes through with its due date; the reload shows no false refusal | | |
| A-15 | LIB-36, LIB-80 | On the Hold shelf, cancel graduate1's reservation | The receipt says where the copy goes (back on the open shelf) and links back to the hold shelf; SEED-0011 is no longer listed | | |
| A-16 | LIB-40 | Withdraw SEED-0009 with a reason | The copy is withdrawn with the reason; a withdrawal without a reason is refused | | |
| A-17 | LIB-67 | Lend SEED-0009 to `graduate1` | Refused: "This copy has been withdrawn from circulation and cannot be lent." | | |

### Checked by automated tests (shown in the CI run)

| ID | Stories | What is shown | Tests | Result | Client's comment |
|---|---|---|---|---|---|
| A-18 | LIB-26, LIB-31, LIB-37, LIB-66, LIB-73 | Two desks at the same moment never lend one copy twice or give one returned copy to two members; uncollected holds expire after the hold window; data is kept in the database; pages share one layout with the accessibility checks of LIB-73 | `ConcurrentLoanIT`, `ConcurrentReturnIT`, `ConcurrentReservationIT`, `ConcurrentWithdrawalIT`, `HoldExpiryIT`, `HoldExpiryJobIT`, the repository tests, `SiteLayoutIT`, `StatusLabelsIT`, `ErrorPagesIT` (see SRS section 13) | | |

These cannot be done by hand in a short session (two desks in the same millisecond, waiting three days). Say so to the client; the client accepts or rejects them on the test evidence.

## Known limitations to present (part 5)

| Item | Effect for the library |
|---|---|
| Borrowing limit is 3 for every category (BR-02, OQ-02, LIB-48) | The category limits (3 / 4 / 5 / 3) wait for the Library Board; until then academics and graduates also get 3 |
| Wording for lending a withdrawn copy is the team's working assumption (OQ-09) | The client may confirm or change the text |
| Higher category for a member with two statuses is open (BR-07, OQ-08) | The member's single recorded category is used |
| NFR-03 (a new librarian learns the desk in a set time) is not measured | Needs participants who have not used the system; the plan and task cards are ready (LIB-50) |
| Fines are simulated; no payment in the system | The librarian clears a fine after payment at the desk |

## Recording the outcome (part 6)

- **Usability feedback:** where the client hesitated, what they said while working, and every request, each with its step ID.
- **Defects:** every step marked Not accepted becomes a row in the [defect log](../../defect-log.md) and a Jira item. For each one the team states before the delivery whether it is **fixed** (with the PR) or **deferred** (with its effect).
- **Change requests:** a request that changes an agreed requirement goes into the [change log](../change-log.md); do not record a wish as an agreed change.
- **Acceptance decision:** in the client's own words, one of: accepted; accepted with the listed items deferred; not accepted (with what must change). Record who decided and the date.

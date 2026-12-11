# Client acceptance review — 2026-12-11

- **Work item:** LIB-59 ([guide and checklist](acceptance-review-guide.md))
- **Format:** online call on Discord, Friday 2026-12-11
- **Duration:** 30 minutes
- **Client:** simulated client persona "Selin Aydın, Head of Circulation", played by Emir Furkan Oymak
- **Participants:** Emir Furkan Oymak (client), İsmet Özkan (facilitator), İbrahim Yağız Gökay (note-taker), as planned in the guide
- **Technique:** acceptance check of the release candidate against the acceptance criteria of the implemented stories
- **Release candidate:** the commit used in the session is not in the notes. The team's dry run of the same steps used `main` at `3e59914`.

## Checklist results

From the team's notes of the session.

| ID | Result | Seen |
|---|---|---|
| A-01 | Accepted | student1's three loans listed (SEED-0001, SEED-0004, SEED-0006, due 2026-12-23) |
| A-02 | Accepted | `/librarian/desk` refused with 403 "Not allowed" |
| A-03 | Accepted | Six titles with "x of y available"; the search "Database" returns one title |
| A-04 | Accepted | SEED-0011 "On loan", due 2026-12-05; no member named |
| A-05 | Accepted | "You are number 1 in the queue for Synthetic Discrete Mathematics."; My loans shows "Waiting, Number 1" |
| A-06 | Partly | academic1 became number 2, cancelled, and graduate1 stayed number 1. The guide expected a refusal when reserving Synthetic Software Engineering, but no Reserve button is shown while a copy is on the shelf, so the step could not be done as written. Not a defect: the guide was wrong and is corrected in PR #89 |
| A-07 | Accepted | "student1 already has 3 items on loan (limit 3)." |
| A-08 | Accepted | "student2 cannot borrow: 1 overdue item(s)." |
| A-09 | Accepted | The overdue SEED-0011 is first, labelled "Overdue" |
| A-10 | Accepted | "Returned … Fine: 50.00 TL, unpaid. Place the copy on the hold shelf for Synthetic Graduate One until 2026-12-14." |
| A-11 | Accepted | Hold shelf and graduate1's page: "Ready for pickup, Pick up by 2026-12-14 18:55" |
| A-12 | Accepted | student2 sees 50.00 TL; no payment form |
| A-13 | Accepted | "student2 cannot borrow: 50.00 TL unpaid fines." |
| A-14 | Accepted | Preview, then "Cleared the 50.00 TL fine…", then the loan went through, due 2026-12-25; a reload showed no refusal and made no second loan |
| A-15 | Accepted | After the cancel the hold shelf was empty; in the database the reservation is CANCELLED and SEED-0011 AVAILABLE |
| A-16 | Accepted | Without a reason: "Choose a reason: lost, damaged, outdated or other."; with a reason SEED-0009 is WITHDRAWN, reason DAMAGED |
| A-17 | Accepted | "This copy has been withdrawn from circulation and cannot be lent." |
| A-18 | Not checked | Not in the notes |

The notes add that for A-15 and A-16 the receipt text and the success message were not captured in this run; the results were checked in the database instead.

## Findings

Three points in the notes, none of them blocking use:

| ID | Finding |
|---|---|
| F-1 | On the title page an overdue copy is labelled "On loan", not "Overdue" (SEED-0011, due 2026-12-05) |
| F-2 | The return receipt gives the hold deadline as a date only ("until 2026-12-14"); the hold shelf shows the time too ("18:55"). The hold ends at a time (SR-08: 72 hours) |
| F-3 | After a member cancels their own reservation, the receipt's Back link goes to the start page instead of My loans; after a librarian's cancel it goes back to the hold shelf |

## Decisions

| ID | Decision | Decided by |
|---|---|---|
| D-1 | The client accepts the release candidate ("Evet, teslim aldım": "Yes, I accept it") | Client (simulated), 2026-12-11 |
| D-2 | F-1, F-2 and F-3 are fixed before the delivery ("Düzeltelim": "Let's fix them"), decided after the session | Client (simulated), 2026-12-11 |

## Outcome of the findings

| Finding | Status |
|---|---|
| F-1 | Fixed: change request CR-05 (SR-20), test-first (`tdd/LIB-59-red`, `tdd/LIB-59-green`) |
| F-2 | Fixed: the return receipt and the librarian's cancel receipt give the hold deadline with its time. The refusal "This copy is held for another member until <date>." keeps the date only, as worded in BR-01 and SR-01 |
| F-3 | Fixed: a member's cancel receipt leads back to My loans |

No defect-log entry: F-1 is a requirement change (CR-05), F-2 and F-3 are receipt wording and navigation.

## Not recorded

- Whether the known limitations in part 5 of the guide were presented, and the client's view on deferring them (including the category limits, LIB-48).
- Usability feedback in the client's own words beyond the decisions above.

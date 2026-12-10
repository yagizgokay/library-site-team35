# Client session 2 — prototype evaluation and interview guide

| | |
|---|---|
| Work item | LIB-56 |
| Technique | Prototype evaluation (elicitation technique 3): the client uses the working increment, followed by a short structured interview on the open questions |
| Planned duration | 45 minutes |
| Date / time | _to be filled on the day_ (session 1 agreed weekly contact on Wednesday afternoons, S1-Q38) |
| Format | _state exactly what happens: face-to-face, online call, or written role-play_ |
| Client role | Selin Aydın, Head of Circulation (simulated), played by: _name_ |
| Facilitator (runs the prototype) | _name_ |
| Note-taker | _name_ |

This guide is prepared **before** the session. The record of what actually happened goes into a separate file, `session-2-YYYY-MM-DD.md`, made from [TEMPLATE.md](TEMPLATE.md).

## Before the session

- The role-player keeps the persona and answers from session 1 ([record](session-1-2026-12-01.md)). If the persona would not know, or the decision belongs to the Library Board, say so: the question stays **open** with the current working assumption. Do not invent an answer to fill the gap.
- Start the prototype from `main` with the Docker Compose environment and seed data ([setup guide](../../setup-guide.md)). Check before the session that `librarian1` and the member accounts can sign in.
- The seed data has no loans or fines. On the day of the session, after the app has started, load [session-2-demo-data.sql](session-2-demo-data.sql) into the test database (the command is at the top of the file). It gives `student1` three loans, so S2-T03 is refused at the limit when lending `SEED-0002` to `student1`, and gives `student2` a loan of `SEED-0011` that was due 6 days earlier: returning it in S2-T05 creates the fine that `student2` then sees in S2-T09. It refuses to run twice; start from a fresh database to load it again.
- The facilitator does not explain how to do a task unless the client is stuck for about a minute. The note-taker writes down where the client hesitates, what they say while working, and every request for a change.
- Each observation or answer gets the task or question ID (S2-Txx, S2-Qxx).

## Session plan

| Part | Topic | Minutes |
|---|---|---|
| 1 | Opening: what changed since session 1, what is not built yet | 3 |
| 2 | Prototype tasks at the desk | 15 |
| 3 | Prototype tasks as a member | 5 |
| 4 | Open questions from session 1 and the SRS review | 15 |
| 5 | Changes and priorities | 5 |
| 6 | Wrap-up and next session | 2 |

## 1. Opening

Tell the client what they will see and what is **not** built yet, so that missing pages are not recorded as findings:
- Built: sign-in, the circulation desk page (lend with preview, return, withdraw a copy), fines on late return, the member's own loans, reservations and fines page (LIB-72), the catalogue search page (LIB-70), reserving a title from the catalogue with the queue position (LIB-71), clearing a fine at the desk (LIB-63), blocking loans and reservations on unpaid fines (LIB-64), the hold shelf list for librarians (LIB-41), the shared site design with a top bar on every page (LIB-73), the catalogue opening with a list of all titles, 20 per page (LIB-77, CR-02).

## 2. Prototype tasks at the desk

Signed in as `librarian1`, desk monitor size (1366×768 if possible). Give the client the barcode and the member; let them do the rest.

| ID | Task for the client | Observe | Link |
|---|---|---|---|
| S2-T01 | Lend an available copy to an eligible member (not `student2`, whose overdue loan blocks borrowing until S2-T05; for example `graduate1`). | Number of steps; is the preview enough to decide (S1-Q13)? Mouse or keyboard? | UR-01, NFR-04, LIB-39 |
| S2-T02 | Try to lend a copy that is already on loan. | Is the refusal message clear? What else should it say (S1-Q29)? | BR-01, LIB-39 |
| S2-T03 | Try to lend to a member who has reached the limit. | Same as S2-T02 | BR-02, LIB-30 |
| S2-T04 | Record the return of a copy (on time). | Is the receipt clear about where the copy goes next? | UR-02, LIB-33 |
| S2-T05 | Record the return of an overdue copy. | Is the fine shown at the desk understandable? | UR-07, BR-11, LIB-61 |
| S2-T06 | Withdraw a copy as damaged. | Are the reasons right? Is the keyboard enough? | UR-06, LIB-40 |
| S2-T07 | Go from the desk to another page and back. | Found in the LIB-53 check: the desk had no link to the start page or to sign out, and the start page none to the desk. LIB-73 added a top bar on every page (Home, Catalogue, My loans, Circulation desk for librarians, Log out). Can the client find their way with it? | LIB-73 |

## 3. Prototype tasks as a member

Signed in as a member who has a loan and a fine.

| ID | Task for the client | Observe | Link |
|---|---|---|---|
| S2-T08 | Find your loans and their due dates. | Is the due date understandable? | UR-05, LIB-32 |
| S2-T09 | Find your unpaid fines. | Does the member understand why and how to pay (at the desk)? | UR-07, LIB-62 |

## 4. Open questions

The current working assumption is shown so the client can confirm it or change it. A change to a confirmed rule is a change request (part 5).

| ID | Question | Working assumption until answered | Link |
|---|---|---|---|
| S2-Q01 | When on the due day does a loan become overdue: at the time of day it was lent, or at the end of the due day? | End of the due day, 23:59:59 Europe/Istanbul | OQ-07, BR-05, BR-11 |
| S2-Q02 | Are fine days counted as calendar days or as opening days? | Calendar days, Sundays and holidays included | Q9, LIB-61 |
| S2-Q03 | Does any moment on a day after the due day count as a full late day? | Yes, every calendar day after the due day counts in full from 00:00 | OQ-10, LIB-61 |
| S2-Q04 | A person with two statuses counts in the higher category. What is the order of the four categories? | Not decided; ask for the order | OQ-08, BR-07 |
| S2-Q05 | What exactly should the librarian read when trying to lend a withdrawn copy? | Not decided | OQ-09, LIB-67 |
| S2-Q06 | What exactly should the member read when a reservation is refused (copy on the shelf, limit of 5, already reserved, already borrowed, overdue loan, unpaid fines)? | Not decided for BR-12. For an overdue loan or unpaid fines: "Member <member> cannot reserve: has an overdue loan" / "… has unpaid fines" | OQ-12, BR-05, BR-12, LIB-64, LIB-71 |
| S2-Q07 | Who keeps the list of official holidays? | Holidays are a configuration value (BR-20); who maintains the list is open | OQ-11, BR-04, BR-20 |
| S2-Q08 | When a copy on the hold shelf is released or passed to another member, how should the librarian be told to move or relabel it? | Not decided | OQ-13, LIB-41 |
| S2-Q09 | Has the Library Board decided on: library-use-only items, category limits, the fine tariff, the blocking threshold, the exam periods? | OQ-01: all copies loanable. OQ-02: 3 for everyone. OQ-03: the proposed tariff. OQ-05: any unpaid fine blocks. OQ-06: 3 calendar days normally, exam periods as date ranges in configuration | OQ-01 … OQ-06 |
| S2-Q10 | Who represents University IT? Does IT have requirements on hosting, backups or the 99.5 % availability? | Docker Compose test environment is the only deployment target | SH-02, NFR-06 |
| S2-Q11 | "Clear contrast and readable font size": is there a number or a standard you expect? | No number; open | NFR-05 |

## 5. Changes and priorities

| ID | Question | Link |
|---|---|---|
| S2-Q12 | After using the prototype, is there anything you want to work differently? For each request: who asks for it, why, and how urgent it is. | Change log |
| S2-Q13 | Session 1 named three priorities (S1-Q36). Are they still the same after seeing the prototype? | Backlog order |
| S2-Q15 | The team changed the catalogue so that it opens with a list of all titles, 20 per page, instead of an empty search box (CR-02). Is that what members need, and is 20 per page right? | Change log (CR-02) |
| S2-Q16 | The team added a list of all copies out on loan for librarians, overdue loans first (CR-03). Is it useful at the desk, and is anything missing (for example a way to contact the member)? | Change log (CR-03) |
| S2-Q17 | The team added a page for each title that lists its copies and when each is due back, with a Reserve button (CR-04). Is it useful, and should it show anything else (for example the shelf location)? | Change log (CR-04) |

Any change the client asks for is recorded in the session record **and** in the [change log](../change-log.md) with requester, reason and decision. The team does not decide on the change during the session; it is assessed afterwards.

## 6. Wrap-up

| ID | Question | Link |
|---|---|---|
| S2-Q14 | Is next Wednesday afternoon still right for session 3? What would you like to see then? | LIB-56 (weeks 4–5) |

## After the session

1. Within the same day, write `session-2-YYYY-MM-DD.md` from [TEMPLATE.md](TEMPLATE.md): real date, format, participants, observations per task, decisions, open questions with assumptions, requirement candidates.
2. Update SRS section 12: mark each answered open question with the answer and the session ID, or keep it open with its assumption.
3. Record each change request in the [change log](../change-log.md) and create or update the Jira item (for example LIB-48 for category limits).
4. Update the Jira items whose open questions were answered (LIB-41, LIB-61, LIB-67, LIB-71).

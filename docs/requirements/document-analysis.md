# Document analysis — library circulation regulations

| | |
|---|---|
| Work item | LIB-20 |
| Technique | Document analysis (elicitation technique 2, complementary to the client interview LIB-19) |
| Date | 2026-11-30 |
| Analyst | İbrahim Yağız Gökay |
| Status | Updated after client session 1 (2026-12-01, see §6) and after review (2026-12-02) |

## 1. Purpose

Before the first client session, collect circulation rules from real university library regulations so that our simulated client's rules are grounded in practice rather than invented by the team. Each finding produces a requirement **candidate** (not an approved requirement) and, where relevant, a question for the client.

## 2. Sources

| ID | Document | Issuer | Version / date | Accessed |
|---|---|---|---|---|
| D1 | Software Engineering Semester Project 2026 Fall, §13 "Topic 15 Library Site" | Course instructor | 2026 Fall | 2026-11-30 |
| D2 | [Ödünç Hizmetleri Yönergesi](https://kutuphane.marmara.edu.tr/dosya/kutuphane/belgeler/odunc_yonergesi.pdf) (Loan Services Directive) | Marmara University Libraries | Art. 11 refers to Senate decision 27 Feb 2007, no. 252-3 | 2026-11-30 |
| D3 | [Circulation Policy](https://libraries.olemiss.edu/about/policies/circulation/) | University of Mississippi Libraries | No date shown on page | 2026-11-30 |

D2 was read in full (13 articles). D3 is a short web page; it states loan periods, item limits and renewals but nothing about holds, overdue rules or lost items. The D3 figures in F4, F5, F6 and F13 were re-checked against the page text on 2026-12-02.

## 3. Findings

Article numbers refer to D2 unless another source is named. English wording is our translation.

| # | Topic | What the documents say | Our current assumption | Candidate |
|---|---|---|---|---|
| F1 | Copies vs titles | D1: item records and individual copies; copy states Available, Loaned, Reserved, Withdrawn | Same | DA-01 |
| F2 | Who may borrow | Art. 3: academic staff, administrative staff and students may borrow; outsiders may only read inside the library | Students and academic staff | DA-02 |
| F3 | Identity at the desk | Art. 5A: identity must be shown for every loan; another person's card may not be used | Librarian lends at the desk | DA-03 |
| F4 | Non-loanable material | Art. 5B: reference works, periodicals, music scores, reserve items, atlases/maps, rare books are library-use only. D3: "Reference materials do not circulate." | Not modelled | DA-04 |
| F5 | Borrowing limit by category | Art. 5F: academic staff 10 books; administrative staff and graduate students 10; undergraduate and associate-degree students 5. D3: university faculty, staff and students unlimited (max 10 DVDs); other borrowers 20 | One limit (3) for every member | DA-05 |
| F6 | Loan period by category | Art. 5F: academic staff 30 days; administrative staff and graduate students 15 days; undergraduate students 10 days. D3 (books): undergraduate 28 days, graduate 16 weeks, faculty/staff 1 year | 14 days for every member | DA-06 |
| F7 | Member in two categories | Art. 5F: a member with two statuses is treated only under the higher one | Not considered | DA-07 |
| F8 | Reservation eligibility | Art. 6a: a reservation is placed on a title that is **on loan** | Reserve only when no copy is available | DA-08 |
| F9 | Queue order | Art. 6a: reservations are queued by request date | First come, first served | DA-09 |
| F10 | Hold pickup window | Art. 6c: if the member does not borrow the reserved item within **three days** of being notified, it goes to the next member in the queue | 3-day hold, then expiry | DA-10 |
| F11 | Reservation limit | Art. 6d: a member may reserve as many items as they may borrow | Not decided | DA-11 |
| F12 | Notification | Art. 6b: the member is told by e-mail when the reserved item is returned or the reservation is cancelled | E-mail deferred | DA-12 |
| F13 | Renewals | Art. 7a: two renewals if nobody has reserved the item; Art. 7b/7c: no renewal when the member has an overdue item or the item is reserved. D3: up to three renewals | Renewals deferred | (deferred) |
| F14 | Overdue consequences | Art. 5E: members with overdue items or an active penalty may not borrow. Art. 8b: up to 10 days late → one day of borrowing ban per late day; beyond 10 days → 25 kuruş per item per day. Art. 5E: fines apply only to days the library is open — not on Sundays, national or religious holidays, or official holidays | Fines out of scope | DA-13 |
| F15 | Lost or damaged items | Art. 8e/8f: the member replaces a lost item; damaged items are treated as lost; reporting period max 7 days | Withdraw a copy with a reason | DA-14 |
| F16 | Leaving the university | Art. 4: staff leaving and graduating students must get a "no outstanding obligations" clearance from the library | Not considered | DA-15 |
| F17 | Recall | Art. 5C/7d: the library may recall an item before its due date; it must be returned within 3 working days | Not considered | (deferred) |

## 4. Requirement candidates

Status of every candidate: **Proposed** — to be confirmed, changed or rejected with the client (LIB-19), then moved into the SRS (LIB-21) with an ID.

| ID | Candidate statement | Source | Notes |
|---|---|---|---|
| DA-01 | The system shall record each title (item) once and each physical copy separately, each copy with its own state. | D1 | Core of the data model |
| DA-02 | Only registered members (students and staff) shall be able to borrow; other visitors are not members of the system. | F2 | Outsiders out of scope |
| DA-03 | Only a librarian shall record loans and returns, after identifying the member. | F3 | Supports "only staff lend/return" (D1) |
| DA-04 | The system shall refuse a loan of a copy marked as library-use-only. | F4 | Needs a "loanable" flag on item or copy — **open question Q4** |
| DA-05 | The borrowing limit shall depend on the member's category. | F5 | Both documents differ by category. This is also the course's change challenge for Topic 15 — **open question Q1** on whether to start with one limit |
| DA-06 | The loan period shall depend on the member's category. | F6 | **Q2** |
| DA-07 | A member with two categories shall be treated under the higher one. | F7 | Only relevant if DA-05/06 are accepted |
| DA-08 | A member shall be able to reserve a title only when no copy of it is available. | F8 | Confirms current assumption |
| DA-09 | Waiting reservations shall be served in order of request time. | F9 | Confirms FIFO; skipping ineligible members is **not** covered by the documents — **Q5** |
| DA-10 | A held copy not collected within the hold window shall pass to the next waiting member. | F10 | Window length and calendar vs working days — **Q3** |
| DA-11 | A member's number of open reservations shall not exceed their borrowing limit. | F11 | Alternative to a fixed number |
| DA-12 | A member shall see in the system when their reservation is ready. | F12 | In-app status instead of e-mail (e-mail deferred) |
| DA-13 | A member with an overdue loan or unpaid fines above the threshold shall not be able to borrow or reserve. | F14 | Confirmed in S1-Q11. Fines are in scope as a simulation (decided in client session 1, S1-Q11); threshold OQ-05; whether fine days are calendar or opening days — **Q9** |
| DA-14 | A librarian shall be able to withdraw a lost or damaged copy, recording the reason. | F15 | Replacement purchase out of scope |
| DA-15 | A member whose membership has ended shall not be able to borrow or reserve. | F16 | Maps to an "active" flag on the member |

## 5. Ambiguities found

1. **"Three days" — calendar or working days?** Art. 6c (hold pickup) says "üç gün" (three days), while Art. 5C and 7d (recall) say "3 iş günü" (three working days). The directive therefore distinguishes the two, which suggests the hold window is in calendar days, but it does not say so explicitly. Our requirement must state the unit and the exact boundary (for example: still valid at the deadline, expired after it).
2. **When does the hold window start?** Art. 6c counts from "the date notified to the member", which depends on e-mail. Without e-mail (deferred), the start must be the moment the copy is set aside.
3. **Does a reservation count toward the borrowing limit?** Art. 6d limits the number of reservations to the borrowing limit but does not say whether loans and reservations are counted together.
4. **Skipping members at their limit.** Neither document says what happens when the first waiting member cannot borrow (limit reached or overdue). This must be decided by the client.
5. **Fine days — calendar or opening days?** D2 Art. 5E counts fines only for days the library is open. The client's rule in S1-Q11 ("days overdue minus grace") does not say which days are counted. Raised as **Q9** for the next client session.

## 6. Comparison with the client interview

Client session 1 was held on 2026-12-01 ([record](client-sessions/session-1-2026-12-01.md)). The table compares each finding with the client's answer; "Agrees" rows confirm the candidate, the others record a difference and who decides.

| Finding | Regulations say | Client said (session 1) | Result |
|---|---|---|---|
| F1 Copies vs titles | Item records and individual copies with states (D1) | Title by ISBN, each copy by unique barcode with its own state (S1-Q06) | Agrees — DA-01 confirmed |
| F2 Who may borrow | Staff and students; outsiders read only (D2 Art. 3) | Same; four categories incl. administrative staff (S1-Q02) | Agrees — DA-02 confirmed |
| F3 Identity at the desk | Identity shown for every loan (D2 Art. 5A) | Only librarians lend; preview shows the member before confirming (S1-Q04, Q13) | Agrees — DA-03 confirmed |
| F4 Non-loanable material | Reference, periodicals, rare books not lent (D2 Art. 5B; D3) | Same in practice, but inclusion in this release is for the Board (S1-Q07) | **Open OQ-01** — assume all catalogued copies loanable |
| F5 Limit by category | 5 / 10 / 10 by category (D2 Art. 5F); unlimited for D3 staff and students | Today 3 for everyone; client proposes 3 / 4 / 5 / 3, needs Board ratification (S1-Q09) | **Differs, open OQ-02** — 3 for all until ratified; then change request (LIB-48) |
| F6 Loan period | 10 / 15 / 30 days (D2 Art. 5F) | 14 days for students and administrative staff, 30 for academic staff; closed day → next opening day (S1-Q10) | **Differs** — client's values adopted (library's own decision) |
| F7 Two categories | Higher status applies (D2 Art. 5F) | Same (S1-Q02) | Agrees — DA-07 confirmed |
| F8 Reservation eligibility | Only on loaned titles (D2 Art. 6a) | Only when no copy available and at least one not withdrawn; no duplicate (S1-Q14) | Agrees — DA-08 confirmed |
| F9 Queue order | By request date (D2 Art. 6a) | By reservation time; ineligible members skipped but keep their place (S1-Q16, Q17) | Agrees, and fills ambiguity 4 |
| F10 Hold window | 3 days after notification (D2 Art. 6c) | Normally **3 days**; **2 calendar days (48 h)** in exam periods; counted from the moment the copy is set aside; valid at the deadline (S1-Q18, corrected 2026-12-02) | **Agrees** for normal periods; **differs** only in exam periods (shorter window). Resolves ambiguity 2; ambiguity 1 is resolved for the exam-period window, open for the normal window (OQ-06, together with who defines exam periods) |
| F11 Reservation limit | Up to the borrowing limit (D2 Art. 6d) | Fixed maximum of 5 open reservations per member (S1-Q15) | **Differs** — client's value adopted; resolves ambiguity 3 |
| F12 Notification | E-mail (D2 Art. 6b) | No e-mail in this release; "Ready for pickup" on My Library (S1-Q20) | Agrees with DA-12 |
| F13 Renewals | Two renewals unless reserved (D2 Art. 7); up to three (D3) | Deferred: "Can wait: … renewals" (session wrap-up) | Deferred — not in this release |
| F14 Overdue | Borrowing ban and daily fines (D2 Art. 5E, 8b) | Overdue members or members with unpaid fines above the threshold may not borrow or reserve; category fines proposed by the team, client accepted (S1-Q11) | Blocking confirmed (DA-13). Fines in scope **as a simulation** (decided in client session 1, S1-Q11): calculated on return and shown to member and librarian; payment made physically at the desk; librarian clears the fine. Tariff open (OQ-03), blocking threshold open (OQ-05), calendar vs opening days open (Q9) |
| F15 Lost or damaged | Member replaces item (D2 Art. 8e–f) | Withdraw with mandatory reason (lost, damaged, outdated, other); only available copies (S1-Q23, Q24) | Agrees — DA-14 confirmed |
| F16 Leaving the university | Clearance needed (D2 Art. 4) | Inactive members cannot borrow or reserve but can return (S1-Q12) | Agrees — DA-15 confirmed |
| F17 Recall | Library may recall before the due date (D2 Art. 5C, 7d) | Not discussed in session 1 | Not in scope for this release; no candidate |

## 7. Questions for client session 1 (LIB-19)

Answer references point to the [session 1 record](client-sessions/session-1-2026-12-01.md).

- **Q1** Do all members have the same borrowing limit, or does it depend on category (student, graduate, academic staff)? What are the numbers? — answered in S1-Q09.
- **Q2** Is the loan period the same for everyone? How many days? — answered in S1-Q10.
- **Q3** How long is a returned copy held for the waiting member? Calendar or working days, and is the copy still held on the last day? — answered in S1-Q18.
- **Q4** Are there titles or copies that may never be borrowed (reference, reserve)? Should the system know about them? — answered in S1-Q07.
- **Q5** If the first waiting member is at their limit when a copy comes back, should the copy go to the next member? Does the skipped member keep their place? — answered in S1-Q17.
- **Q6** Should members with an overdue loan be blocked from borrowing? — answered in S1-Q11.
- **Q7** Can a member hold several reservations? Is there a maximum? — answered in S1-Q15.
- **Q8** Who may cancel a reservation — the member, the librarian, or both? — answered in S1-Q21.

## 8. Question for the next client session

- **Q9** Are fine days counted as calendar days or only as days the library is open (D2 Art. 5E excludes Sundays and public holidays)? Relates to OQ-03 and OQ-05.

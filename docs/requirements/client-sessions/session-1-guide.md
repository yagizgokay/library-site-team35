# Client session 1 — interview guide

| | |
|---|---|
| Work item | LIB-19 |
| Technique | Structured interview with the simulated client (elicitation technique 1) |
| Planned duration | 40–45 minutes |
| Date / time | _to be filled on the day_ |
| Format | _state exactly what happens: face-to-face, online call, or written role-play_ |
| Client role | Head of Circulation (simulated), played by: _name_ |
| Interviewer | _name_ |
| Note-taker | _name_ |

This guide is prepared **before** the session. The record of what was actually said goes into a separate file, `session-1-YYYY-MM-DD.md`, made from [TEMPLATE.md](TEMPLATE.md).

## Before the session

- The client role-player reads the [document analysis](../document-analysis.md) (Marmara University directive, D2) beforehand and uses it as "our library's current regulation". Answers should be realistic and consistent with it, or explain why our library differs.
- The role-player answers in character. If the persona would not know, or the decision belongs to the library policy board, say so: the question is then logged as **open**, with the assumption the team uses meanwhile. Do not invent an answer to fill the gap.
- The note-taker writes down answers as close to the words used as possible, and marks each decision and open question with the question ID (S1-Qxx).

## Session plan

| Part | Topic | Minutes |
|---|---|---|
| 1 | Context and roles | 5 |
| 2 | Items and copies | 4 |
| 3 | Loans | 8 |
| 4 | Returns and reservations | 10 |
| 5 | Withdrawals | 3 |
| 6 | Simultaneous desk actions | 4 |
| 7 | Messages and errors | 3 |
| 8 | Quality expectations (NFRs) | 5 |
| 9 | Priorities and wrap-up | 3 |

The "Link" column shows the requirement candidate (DA-xx, from the document analysis) or Jira story the answer feeds.

## 1. Context and roles

| ID | Question | Link |
|---|---|---|
| S1-Q01 | Can you describe a normal day at the circulation desk? How many desks are open at the same time, and at peak hours how many people are waiting? | LIB-31, NFRs |
| S1-Q02 | Which member categories do you have (undergraduate, graduate, academic staff, administrative staff, others)? | DA-02, DA-05 |
| S1-Q03 | Who decides circulation rules such as limits and loan periods? Who can approve exceptions? | Stakeholders |
| S1-Q04 | What may a member do alone, without a librarian? What must only librarians do? | DA-03, LIB-38 |
| S1-Q05 | What information about a loan may a member see? Should a member ever see who has borrowed a copy? | LIB-27, privacy |

## 2. Items and copies

| ID | Question | Link |
|---|---|---|
| S1-Q06 | How do you identify a physical copy at the desk (barcode, shelf number)? Can two copies of the same title be treated differently? | DA-01, LIB-26 |
| S1-Q07 | Are there titles or copies that can never be borrowed (reference, reserve, rare books)? Should the system know about them? | DA-04 |
| S1-Q08 | When a member searches, what do they need to see: number of available copies, due date of loaned copies, location? | LIB-27 |

## 3. Loans

| ID | Question | Follow-up | Link |
|---|---|---|---|
| S1-Q09 | How many items may a member borrow at the same time? Is it the same for every category? | If different: the numbers per category. If a member belongs to two categories? | DA-05, DA-07, LIB-30 |
| S1-Q10 | How long is a loan? Is it the same for every category? | Calendar days? What if the due date is a closed day? | DA-06, LIB-29 |
| S1-Q11 | Should a member with an overdue item be able to borrow more? | Fines themselves are out of scope — only blocking | DA-13 |
| S1-Q12 | What happens with members who graduated or left? | Can they still return items? | DA-15 |
| S1-Q13 | Before confirming a loan, what does the librarian need to check on screen? | Name of member, title, due date | LIB-39 |

## 4. Returns and reservations

| ID | Question | Follow-up | Link |
|---|---|---|---|
| S1-Q14 | When can a member reserve a title? Only when every copy is out? | What if a copy is on the shelf? | DA-08, LIB-35 |
| S1-Q15 | How many open reservations may a member have? | Same as borrowing limit (as in D2 Art. 6d)? | DA-11 |
| S1-Q16 | When a reserved title comes back, who gets the copy? | Order by request time? | DA-09, LIB-34 |
| S1-Q17 | If the first waiting member has reached their limit or is blocked, what happens to the copy? | Does the skipped member keep their place? | DA-09, LIB-34 |
| S1-Q18 | How long is the copy kept for the member? Calendar or working days? Is it still valid on the last day? | When does the period start without e-mail? | DA-10, LIB-37 |
| S1-Q19 | What happens when the member does not collect it in time? | Back into the queue or removed? | LIB-37 |
| S1-Q20 | How does the member learn the copy is ready, if we do not send e-mails? | Is seeing it in their account enough? | DA-12 |
| S1-Q21 | Who may cancel a reservation: the member, the librarian, both? | What happens to a copy already set aside? | LIB-36 |
| S1-Q22 | What should happen if someone tries to return a copy that is not on loan? | | LIB-33 |

## 5. Withdrawals

| ID | Question | Follow-up | Link |
|---|---|---|---|
| S1-Q23 | When do you remove a copy from circulation (lost, damaged, old)? Do you need to record the reason? | | DA-14, LIB-40 |
| S1-Q24 | Can a copy that is currently on loan or set aside be withdrawn? | | LIB-40 |
| S1-Q25 | If the last copy of a title is withdrawn, what happens to members waiting for it? | | LIB-40 |

## 6. Simultaneous desk actions

| ID | Question | Link |
|---|---|---|
| S1-Q26 | Two librarians at different desks try to lend the **same** copy at the same moment. What should happen? | LIB-31 |
| S1-Q27 | A member with one free loan slot borrows at two desks at the same time. What should happen? | LIB-31 |
| S1-Q28 | Two copies of the same reserved title are returned at the same time at two desks. Who should get them? | LIB-34 |

## 7. Messages and errors

| ID | Question | Link |
|---|---|---|
| S1-Q29 | When a loan is refused, what should the librarian be told? Which details help (due date, limit, who it is held for)? | LIB-29, LIB-39 |
| S1-Q30 | What language and tone should messages use? Turkish, English, both? | NFR |

## 8. Quality expectations (NFRs)

Ask for numbers; "fast" or "easy" is not enough.

| ID | Question | Link |
|---|---|---|
| S1-Q31 | How quickly must a loan or return be confirmed for desk work to feel acceptable? At the busiest time, how many librarians and members use it at once? | NFR performance |
| S1-Q32 | Roughly how many titles, copies and members does the library have? | NFR performance (data size) |
| S1-Q33 | How long may it take to train a new desk assistant? How many steps should a loan take? | NFR usability |
| S1-Q34 | Do librarians work mostly with the keyboard? Any accessibility needs (old screens, large text)? | NFR usability |
| S1-Q35 | During which hours must the system be available? | NFR availability |

## 9. Priorities and wrap-up

| ID | Question | Link |
|---|---|---|
| S1-Q36 | Of everything we discussed, which three rules matter most to you? Which could wait? | Backlog priority |
| S1-Q37 | Are any of these rules likely to change soon? | Change management |
| S1-Q38 | When can we show you a first working version, and how should we contact you each week? | LIB-56 |

## After the session

1. Within the same day, write `session-1-YYYY-MM-DD.md` from [TEMPLATE.md](TEMPLATE.md): real date, format, participants, findings, decisions, open questions with assumptions, requirement candidates.
2. Fill §6 of the [document analysis](../document-analysis.md) with every point where the client's answer differs from the regulations.
3. Update the assumptions marked "confirm in client session 1" in Jira (LIB-29, LIB-30, LIB-34) with the confirmed values, or log them as open questions.
4. Hand the decisions to the requirements baseline (LIB-21).

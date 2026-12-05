# Client and stakeholders

Work item: LIB-18. Sources: [client session 1 record](requirements/client-sessions/session-1-2026-12-01.md) (S1-Qxx), [kickoff record](meetings/2026-12-01-kickoff.md) §7, project proposal (LIB-11) §2 and §5. Anything not stated in a source is marked **Assumption** or listed as an open question.

## 1. Simulated client

The client is **simulated**, as the course guide allows. No real library or person is involved, and no statement in this repository is presented as coming from a real organization.

| | |
|---|---|
| Persona | **Selin Aydın**, Head of Circulation of a university central library (simulated) |
| Played by | Emir Furkan Oymak |
| Role | Runs the circulation desks and enforces the circulation rules; may grant only a rare, documented exception (e.g. hospitalisation). Does not set policy (S1-Q03) |
| Goals | In priority order (S1-Q36): (1) correct loan and return states, never lending a copy twice or misallocating a return; (2) a fair reservation queue that skips ineligible members and has a clear hold expiry; (3) overdue blocking and category-based fines |
| Operating context | 2 circulation desks open at the same time; 8–12 people queue at class changes and lunch, 15–20 in exam weeks (S1-Q01). Desk hours Mon–Fri 08:30–22:00, Sat 10:00–17:00, closed Sundays and official holidays (S1-Q35). About 5,000 titles, 12,000 copies, 2,000 active members (S1-Q32). Rules are applied by hand today (proposal §2) |
| Reference regulation | The role-player uses the Marmara University loan directive (D2 in the [document analysis](requirements/document-analysis.md)) as "our library's current regulation" and explains where our library differs |
| Role-player rules | Answers in character. When the persona would not know, or the decision belongs to the Library Board, the question is logged as open with the team's working assumption; no answer is invented to fill the gap ([session 1 guide](requirements/client-sessions/session-1-guide.md)) |
| Contact | Weekly, Wednesday afternoon, through the project channel or written review notes (S1-Q38). Every session is recorded with its real date, format and participants |

## 2. Stakeholders

| Stakeholder | Type | Goals | Conflicts | Decision authority | Contact arrangement |
|---|---|---|---|---|---|
| Head of Circulation (client) | Client; indirect user | See §1 | Wants category limits (proposed 3 / 4 / 5 / 3) but cannot set them without the Board (S1-Q09) | Desk practice; rare documented exceptions (S1-Q03) | Weekly session, see §1 |
| Library Board | Policy owner; **affected without using the system** | Circulation rules that are applied as approved and can be changed without reprogramming: the Board changes limits, hold windows and fine rates regularly (S1-Q37) | Its open decisions block final values: library-use-only items (OQ-01), category limits (OQ-02), fine tariff (OQ-03), blocking threshold (OQ-05), exam periods (OQ-06) | Borrowing limits, loan periods, hold windows, fine tariffs (S1-Q03) | No direct contact; represented by the client, who reports Board decisions in client sessions. **Assumption:** the role-player also answers for the Board when the client says a decision has been taken |
| Librarian / desk assistant | **Operator**; daily user | Fast lending and returns: a loan in at most 3 steps with a preview, confirmed within 2 s (S1-Q13, Q31, Q33); keyboard-only work on 1366×768 screens (S1-Q34); learn all desk functions in 30 min (S1-Q33); exact refusal messages (S1-Q29) | Speed at peak queues versus the checks the rules require (preview step, eligibility); cannot override rules when a member asks for an exception (S1-Q03) | None over rules; lends, records returns, withdraws copies, clears fines after payment at the desk (S1-Q04) | **Assumption:** represented by the client; no separate role-player yet. Desk-assistant feedback is collected in client session 2 (LIB-56) |
| Members: undergraduate, graduate, academic staff, administrative staff | User | See availability and the earliest due date (S1-Q08); a fair queue position; see own loans, reservations and fine balance (S1-Q04); privacy: never see who holds a copy or who is ahead in the queue (S1-Q05) | Academic staff have a longer loan period (30 days, S1-Q10), a proposed higher limit (S1-Q09) and a lower proposed fine (OQ-03); category rules may be seen as unequal treatment | None; requests go through the Board | **Assumption:** no direct contact; members' view is represented by the client |
| University IT | Affected; runs the service (**assumption**) | Not discussed in a session yet. Named as a stakeholder at the kickoff (§7) | Availability of at least 99.5 % during desk hours (S1-Q35) depends on hosting that the team does not control | **Assumption:** hosting and backups | Not yet arranged: open question SH-02 |

Out of scope: external visitors may read inside the library but cannot borrow (S1-Q02), so they have no account in the system.

## 3. Independent requirement reviewer

**Darya Leven**, an agreed role-player from outside the team (SH-01). The reviewer is not a member of Team 35 and did not write any of the requirements, so the review is independent of the authors.

- **Decision:** the team agreed on 2026-12-06 to use this role-player as the independent reviewer. The proposal (LIB-11) had asked the instructor whether another team or the instructor should review; an agreed role-player is one of the reviewers that LIB-24 allows, so the team no longer waits for that answer.
- **Consent:** Darya Leven agreed on 2026-12-06 to be named in this repository as the reviewer (confirmed to İsmet Özkan).
- The review itself and its findings are recorded by LIB-24.

## 4. Open questions

| ID | Question | Owner | Working assumption until answered |
|---|---|---|---|
| SH-01 | Who is the independent requirement reviewer: the instructor, another team or an agreed role-player? | Team | **Answered 2026-12-06 (team decision):** Darya Leven, agreed role-player outside the team (§3) |
| SH-02 | Who represents University IT, and does it have requirements on hosting, backups or the 99.5 % availability? | Team and client | Ask in client session 2 (LIB-56); until then the team's Docker Compose test environment is the only deployment target |

Board decisions still open from session 1 (OQ-01 to OQ-06) are listed in the [session 1 record](requirements/client-sessions/session-1-2026-12-01.md) §11 and are not repeated here.

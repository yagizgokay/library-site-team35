# Team kickoff meeting

> Fill this in **during** the meeting. Write only what was actually said and decided.
> After the meeting: rename the file to the real date (`YYYY-MM-DD-kickoff.md`) and delete this note.

| | |
|---|---|
| Work item | LIB-12 |
| Date / time | |
| Place / medium | |
| Attendees | İbrahim Yağız Gökay, Emir Furkan Oymak, İsmet Özkan |
| Absent | |
| Note-taker | |

## 1. Accounts and setup

| Check | Yağız | Emir | İsmet |
|---|---|---|---|
| GitHub invitation accepted (Write) | | | |
| Jira access works | | | |
| `git config user.name` / `user.email` match GitHub account | | | |
| `./mvnw clean verify` passes locally | | | |

Problems / follow-ups:

## 2. Working agreement (`CONTRIBUTING.md`)

| Topic | Draft says | Decision | Changed? |
|---|---|---|---|
| Branch names | `feature/LIB-<n>-<slug>`, `fix/LIB-<n>-<slug>` | | |
| Commit subject | Starts with `LIB-<n>:` | | |
| TDD steps and tags | RED → GREEN → REFACTOR, tags `tdd/LIB-<n>-red/green`, output in `docs/evidence/tdd/` | | |
| TDD cycles per member | At least one per member | | |
| Review rule | 1 approval from a non-author, oldest item in Review first | | |
| Merge method | Merge commit, no squash | | |
| Generative AI use | Each member records own use in `docs/ai-usage.md`; must be able to explain every line | | |

Other changes:

## 3. Workflow policies (`docs/kanban/workflow-policies.md`)

| Topic | Draft says | Decision |
|---|---|---|
| Columns | Backlog → Ready → In Progress → Review → Done | |
| WIP limit: Ready | 4 | |
| WIP limit: In Progress | 3 | |
| WIP limit: Review | 2 | |
| Pull rule | Finish own work → review others → pull new | |
| Blocked items | Flag + comment with reason | |
| WIP breach | Record in `docs/kanban/wip-breaches.md` | |
| Cycle time start | In Progress | |
| Cycle time end | Done | |

Discussion notes (e.g. Review currently full with LIB-19 and LIB-20, LIB-26 waiting):

## 4. Definition of Done (`docs/kanban/definition-of-done.md`)

| Change proposed | By | Accepted? |
|---|---|---|
| | | |

## 5. Communication and coordination

| Topic | Decision |
|---|---|
| Communication channel | |
| Weekly improvement meeting (day, time) | |
| Expected response time for review requests | |

| Coordination area | Responsible member |
|---|---|
| Jira board and flow metrics | |
| GitHub, CI and Docker | |
| Requirements, SRS and client sessions | |
| Report and evidence index | |

Responsibility means coordinating, not doing all of the work.

## 6. Project calendar

| Item | Decision |
|---|---|
| Project week 1 starts on | |
| Submission deadline(s) | |

## 7. Joint work items

| Item | What was done in the meeting | Next step / owner |
|---|---|---|
| LIB-11 Proposal | | |
| LIB-18 Stakeholders (`docs/stakeholders.md`) | | |
| LIB-13 Jira board WIP limits | | |
| PR #1 CLAUDE.md: reviewer | | |
| PR #2 LIB-20: reviewer | | |
| PR #3 LIB-19: reviewer | | |
| PR #4 LIB-26: reviewer | | |

## 8. Decisions summary

| # | Decision | Recorded in |
|---|---|---|
| D1 | | |
| D2 | | |

## 9. Actions

| # | Action | Owner | Due |
|---|---|---|---|
| A1 | Set the three documents to v1.0 and add the agreement date to their history tables | | |
| A2 | Add "Project week 1" date to `CLAUDE.md` | | |
| A3 | Move LIB-12 to Done | | |
| | | | |

## 10. Agreement

The three members reviewed `CONTRIBUTING.md`, `docs/kanban/workflow-policies.md` and `docs/kanban/definition-of-done.md` and agreed the versions above.

| Member | Agreed (yes/no) |
|---|---|
| İbrahim Yağız Gökay | |
| Emir Furkan Oymak | |
| İsmet Özkan | |

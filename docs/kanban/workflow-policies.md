# Kanban workflow and policies

Status: **v1.0** — agreed by all three members at the kickoff meeting on 2026-12-01 (LIB-12, [kickoff record](../meetings/2026-12-01-kickoff.md)). Copy the policies into the Jira column descriptions. Record every change in the history table.

## What a work item is
One user-visible behaviour (a story with acceptance criteria) or one process deliverable (task), small enough to finish in about **two working days**. Larger items are split; the original goal is kept in the parent epic.

Workflow starts when an item enters **Ready** (commitment point) and ends when it enters **Done** (delivery point).

## Columns, WIP limits and exit policies

| Column | WIP limit | An item may leave this column when… |
|---|---|---|
| Backlog | – | It has a user story / description, measurable acceptance criteria and a priority. |
| Ready | 4 | Dependencies are resolved. Owner pulls from the **top**. |
| In Progress | 4 | TDD done (RED, GREEN, REFACTOR evidence for core rules); `./mvnw clean verify` green; PR opened. |
| Review | 4 | A non-author member approved; all comments answered; CI green on the PR. |
| Done | – | Merged to `main`, CI green on `main`, docs updated (see [Definition of Done](definition-of-done.md)). |

## Policies
- **Stop starting, start finishing:** if Review is full, help review before pulling new work.
- **Blocked work:** set the Jira **Flag** and comment the reason + date. Blocked items still count against WIP.
- **WIP breaches:** allowed only with a reason, logged in [wip-breaches.md](wip-breaches.md) and discussed at the next improvement meeting.
- **Classes of service:** Expedite (critical defect, max 1 at a time, may exceed WIP), Fixed date (checkpoint deliverables), Standard.
- **Improvement meeting:** weekly, notes in `docs/retrospectives/`.

## Flow metrics (measured from Jira)
- **Cycle time:** from the transition into **In Progress** to the transition into **Done**.
- **Lead time:** from entering **Ready** to entering **Done**.
- **Throughput:** items moved to Done per week.
- **WIP** per column and **work item age** (time since entering In Progress) for unfinished items.
Results: [flow-metrics.md](flow-metrics.md).

## History
| Date | Change | Reason |
|---|---|---|
| | v0.1 draft | |
| 2026-12-01 | v1.0 agreed at the kickoff meeting (LIB-12); no changes to the draft | Agreed by İbrahim Yağız Gökay, Emir Furkan Oymak, İsmet Özkan |
| 2026-12-02 | In Progress WIP limit 3 → 4 | Three-person team: coordination items (kickoff, GitHub setup) held all three slots and blocked new work. Agreed by all three members. See PI-1 |
| 2026-12-03 | Review WIP limit 2 → 4 | Team decision: Review was full (2/2: LIB-11, LIB-21) while items waited for a non-author reviewer. Set on the Jira board and in the Review status description (LIB-13). See PI-2 |

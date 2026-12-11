# Flow metrics

Source: Jira Control Chart and Cumulative Flow Diagram (space LIB). Export the raw data (CSV) to this folder at each checkpoint.
Cycle time = In Progress → Done (see [workflow-policies.md](workflow-policies.md)).

Raw data for weeks 1–3, exported on 2026-12-10: [jira-status-history-2026-12-10.csv](jira-status-history-2026-12-10.csv) (every status change of every item, from the Jira REST API) and [pull-requests-2026-12-10.csv](pull-requests-2026-12-10.csv) (every merged PR: opened, first commit, first review, merged). Weeks start on Tuesday (week 1 = 2026-11-24). Throughput counts items that entered Done in the week; cycle time uses the first In Progress and the last Done; the oldest open item is the In Progress or Review item with the longest time since entering In Progress at the end of the week. Epics are left out.

Newer export, 2026-12-11 02:55 (LIB-17): [jira-status-history-2026-12-11.csv](jira-status-history-2026-12-11.csv) and [pull-requests-2026-12-11.csv](pull-requests-2026-12-11.csv). [flow_report.py](flow_report.py) prints the weekly table and the before/after figures of [process-improvements.md](process-improvements.md) from such a pair of files: `python3 docs/kanban/flow_report.py <jira csv> <pull-requests csv> <time of the export>`. On the 2026-12-10 export it gives the weeks 1–3 figures below.

| Week | Throughput | Cycle time median | Cycle time 85th pct | Max WIP In Progress | Max WIP Review | Oldest open item (age) |
|---|---|---|---|---|---|---|
| 1 | 1 | 14 min | 14 min | 1 | 1 | LIB-20, 0.0 d |
| 2 | 27 | 4.7 h | 26.8 h | 4 | 4 | LIB-11, 5.1 d |
| 3 (to 2026-12-10 01:30) | 19 | 2.0 h | 10.7 h | 3 | 4 | LIB-56, 1.2 d |
| 4 | | | | | | |
| 5 | | | | | | |
| 6 | | | | | | |

## Bottlenecks observed
| Date | Where | Evidence | Cause | Action taken | Result |
|---|---|---|---|---|---|
| 2026-12-10 | Review (waiting for the first review) | `pull-requests-2026-12-10.csv`: PR opened → first review, median 8 min (week 2) and 14 min (week 3), 85th percentile 18.0 h and 11.2 h, longest 46.3 h (#1), 45.2 h (#2), 44.9 h (#34); Review at its limit of 4 in weeks 2 and 3 | To be discussed at improvement meeting 1 (LIB-16) | | |

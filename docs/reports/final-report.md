# Final report — Team 35, Library Site

| | |
|---|---|
| Work item | [LIB-54](https://cengyagiz.atlassian.net/browse/LIB-54) |
| Project weeks | 1–6 (week 1 started on 2026-11-24) |
| Release for assessment | tag `v?.?.?`, commit `<sha>` (to be set when the release candidate is accepted, LIB-59) |
| Team | İbrahim Yağız Gökay, Emir Furkan Oymak, İsmet Özkan |
| Method | Kanban (Backlog → Ready → In Progress → Review → Done, WIP limit 4 per column) |
| Evidence index | [evidence-index.md](../evidence-index.md) |

This report points to the versioned artifacts in the repository instead of copying them. Every number in it is to be read from the repository, GitHub or Jira at the release commit, with the source given next to it. The week 3 report ([week-3-progress-report.md](week-3-progress-report.md)) is the earlier state and is not repeated here.

## 1. Scope

What the delivered system does and does not do, against the user requirements.

- Sources: [SRS](../requirements/srs.md) sections 4–7 and the traceability matrix (section 13), [use cases](../uml/use-cases.md).
- To write.

## 2. Decisions

The main design and process decisions and why they were taken.

- Sources: [ADR-001](../adr/ADR-001-pessimistic-locking-for-lending.md), [workflow policies](../kanban/workflow-policies.md), [definition of done](../kanban/definition-of-done.md), [risk register](../risk-register.md).
- To write.

## 3. Deviations from the plan

What changed against the project proposal and the week 3 forecast, and why.

- Sources: [project proposal](../project-proposal.pdf), [week 3 report](week-3-progress-report.md) section 8, Jira.
- To write.

## 4. Requirement changes

Each change request, who decided it and what it changed in the SRS, tests and code.

- Sources: [change log](../requirements/change-log.md), [client sessions](../requirements/client-sessions/), SRS history (section 15).
- To write after client session 2 (LIB-56) and the second change (LIB-57).

## 5. Testing outcomes

- Sources: [TDD evidence](../tdd-evidence.md), [core coverage](../evidence/coverage/core-coverage.md), [fault injection](../evidence/fault-injection.md), [NFR measurement](../evidence/nfr/LIB-50-nfr-measurement.md), [UI checks](../evidence/ui/README.md), [CI failure record](../evidence/ci/LIB-43-ci-failure-record.md), [defect log](../defect-log.md).
- To write at the release commit.

## 6. Limitations

What is known not to work, not measured or only measured on a sample.

- Sources: NFR measurement (NFR-03 and the limits of each run), open defects in the [defect log](../defect-log.md), open questions in the SRS.
- To write.

## 7. Process learning

- Sources: [flow metrics](../kanban/flow-metrics.md), [process improvements](../kanban/process-improvements.md), [WIP breaches](../kanban/wip-breaches.md), [improvement meetings](../retrospectives/), defect patterns in the [defect log](../defect-log.md).
- To write after improvement meeting 2 (LIB-17).

## 8. AI usage

- Source: [ai-usage.md](../ai-usage.md).
- To write: a summary of what the tools were used for, how the output was checked and what had to be corrected.

## 9. Quick-start guide

- Source: [setup guide](../setup-guide.md); checked independently in LIB-47.
- To write: the shortest path from a clean machine to a running system and a green build.

## 10. Demonstration (15 minutes)

| # | Part required by LIB-54 | Candidate evidence | Presenter | Rehearsed |
|---|---|---|---|---|
| 1 | Normal workflow | To choose | | |
| 2 | Invalid or boundary case | To choose | | |
| 3 | A TDD cycle | A row of [tdd-evidence.md](../tdd-evidence.md) and its `tdd/*` tags | | |
| 4 | Requirement-to-test trace | SRS section 13 | | |
| 5 | CI run | GitHub Actions run of the release commit | | |
| 6 | Delivered package | Docker image and [setup guide](../setup-guide.md) | | |
| 7 | One requirement change | [change log](../requirements/change-log.md) | | |
| 8 | One process improvement | [process improvements](../kanban/process-improvements.md) | | |

## 11. Contributions

Each member writes their own part and must be able to explain it.

- İbrahim Yağız Gökay: to write.
- Emir Furkan Oymak: to write.
- İsmet Özkan: to write.

## 12. Review and submission

- [ ] Reviewed by İbrahim Yağız Gökay
- [ ] Reviewed by Emir Furkan Oymak
- [ ] Reviewed by İsmet Özkan
- [ ] Release tag and commit set at the top of this report and in the evidence index
- [ ] Demo rehearsed

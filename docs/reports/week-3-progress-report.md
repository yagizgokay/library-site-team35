# Week 3 integrated progress report — Team 35, Library Site

| | |
|---|---|
| Work item | [LIB-53](https://cengyagiz.atlassian.net/browse/LIB-53) |
| Project week | 3 (week 1 started on 2026-11-24) |
| State described | `main` at `cbbcb44` (merge of PR #43), 2026-12-08 |
| Team | İbrahim Yağız Gökay, Emir Furkan Oymak, İsmet Özkan |
| Method | Kanban (Backlog → Ready → In Progress → Review → Done, WIP limit 4 per column) |

This report points to the versioned artifacts in the repository instead of copying them. Every number below was read from the repository, GitHub or Jira on 2026-12-08; the source is given next to it.

## 1. Summary

- The core circulation workflow works end to end: search, lend with a preview, return, hand a returned copy to the first eligible reservation, hold expiry, cancel a reservation, withdraw a copy, fines on late return and the member's own loans and fines page.
- The first release `v0.1.0` was published from a tag on `main` by the CI release job; a Docker Compose deployment on PostgreSQL 16 and a rollback rehearsal were carried out.
- 64 TDD cycles are recorded with RED and GREEN tags. On `main`, 40 unit and 162 integration tests pass and the core line coverage is 98.4 %.
- An initial check of NFR-01, NFR-04 and NFR-05 on the reference data set met the thresholds in every case checked (section 7); the full measurement is still LIB-50.
- Not done yet: the second client session has not taken place, and the flow-metrics table has not been filled in (sections 2 and 8).

## 2. Feasibility update

The plan in the [project proposal](../project-proposal.pdf) still holds: one coherent circulation workflow, Kanban with WIP limits, deferred features unchanged (no payment processing, renewals, notifications, scanner integration or catalogue maintenance screens).

Risk status (owners and full text in the [risk register](../risk-register.md)):

| Risk | What happened by week 3 | Effect on feasibility |
|---|---|---|
| R-01 Schedule | 41 work items done (Jira), 45 pull requests merged (32 in week 2, 13 on the first day of week 3) | On track for the product; process items (meetings, metrics) are behind, see section 8 |
| R-02 Concurrency | Pessimistic locking decided in [ADR-001](../adr/ADR-001-pessimistic-locking-for-lending.md); concurrency tests `ConcurrentLoanIT` (LIB-31) and `ConcurrentReservationCancelIT` (LIB-36, a race found in review of PR #42 and fixed test-first) | Reduced; competing returns and reservation requests remain open in LIB-66 |
| R-03 Late requirement change | The borrowing limit is already behind a policy interface with the value in configuration; the change to category limits (LIB-48) has not been requested by the client yet | Unchanged |
| R-05 Time-dependent behaviour | Defect D-01: the deployed app used UTC instead of Europe/Istanbul for due days; found in the rollback rehearsal, fixed in LIB-69 with a regression test ([defect log](../defect-log.md)) | Reduced |
| R-06 Simulated-client bias | Independent SRS review by a classmate outside the team ([review record](../reviews/LIB-24-srs-review.md)); 8 open questions logged with working assumptions | Unchanged until client session 2 |
| R-08 Build infrastructure | Two genuine CI failures, both a failed Maven download: on 2026-12-02 in Build & Test on a feature branch, and on 2026-12-08 in the Docker image job on `main` after this report was merged (`84f8886`); both diagnosed in [LIB-43](../evidence/ci/LIB-43-ci-failure-record.md) | Low |

## 3. Requirements

- [SRS](../requirements/srs.md) version 0.5.11 (first baseline 0.2 of 2026-12-02): 9 user requirements, 20 business rules, 18 system requirements, 6 measurable non-functional requirements and 10 organizational requirements, with form-based specifications, a decision table and scenarios with acceptance criteria.
- Sources: [client session 1](../requirements/client-sessions/session-1-2026-12-01.md) (2026-12-01) and the [document analysis](../requirements/document-analysis.md) of two universities' circulation regulations.
- Validation: independent review of SRS v0.2.3 on 2026-12-06 ([LIB-24 record](../reviews/LIB-24-srs-review.md)); findings and decisions are in SRS section 14.
- Traceability: SRS section 13 maps every user requirement to its system requirements, business rules, tests and status (LIB-25); the pull request template asks every story to update it.
- Open questions: OQ-01 to OQ-13 in SRS section 12 (8 rows), each with the working assumption in use; most are to be asked in client session 2 (LIB-56).

## 4. Design

- UML in [docs/uml/](../uml/): use cases, class diagram, sequence diagrams for lending and for a return with allocation, state diagrams (LIB-23).
- Architecture decision [ADR-001](../adr/ADR-001-pessimistic-locking-for-lending.md): pessimistic row locks on the member and then the copy when lending (LIB-31). Hold expiry (LIB-37) and cancelling a reservation (LIB-36) follow the same lock-then-reread pattern; returns are still open in LIB-66.
- Schema: 10 forward-only Flyway migrations (`src/main/resources/db/migration/`), each additive, so a rollback to the previous image works on the newer schema (shown in LIB-46).
- Time is read only from the injected `Clock`, which runs in the configured library time zone (LIB-69).

## 5. Working increment

| Area | Done (work item) | Not yet |
|---|---|---|
| Catalogue | Search by title, author or ISBN with availability per title (LIB-27) | Search page for members (LIB-70) |
| Loans | Lend an available copy with loan period, limit and eligibility rules (LIB-29, LIB-30); competing loans (LIB-31); desk page with preview and confirm (LIB-39) | Refusal wording for a withdrawn copy (LIB-67) |
| Returns and allocation | Record a return (LIB-33); give the copy to the first eligible reservation (LIB-34); fines on late return (LIB-61) | Competing returns (LIB-66) |
| Reservations | Reserve when no copy is available (LIB-35); hold expiry (LIB-37); cancel (LIB-36) | Reserve page and queue position (LIB-71); own reservations page (LIB-72) |
| Librarian operations and access | Sign-in with member and librarian roles (LIB-38); withdraw a copy with a reason (LIB-40) | Hold shelf list (LIB-41) |
| Member pages | Own loans and due dates (LIB-32); own unpaid fines (LIB-62) | Clearing fines (LIB-63); blocking on unpaid fines (LIB-64) |
| Delivery | Seed data (LIB-28); Docker Compose test deployment on PostgreSQL 16 ([LIB-44](../evidence/docker/LIB-44-test-deployment.md)); release `v0.1.0` from a tag (LIB-45); [rollback rehearsal](../evidence/docker/LIB-46-rollback-rehearsal.md) (LIB-46) | Independent setup attempt (LIB-47) |

Acceptance tests for the main workflow run over the real pages (`CirculationAcceptanceIT`, LIB-49). How to run the increment: [setup guide](../setup-guide.md).

## 6. TDD and CI history

TDD ([TDD evidence log](../tdd-evidence.md)):
- 64 cycles, each with a `tdd/LIB-<n>…-red` and `-green` tag (64 RED and 64 GREEN tags on GitHub) and the RED output in `docs/evidence/tdd/`.
- Every member has documented cycles.
- `./mvnw clean verify` on `main` `cbbcb44` (2026-12-08): 40 unit tests and 162 integration tests, all passing; coverage gate met.

Core coverage on `main` `cbbcb44` (JaCoCo, unit and integration tests together; scope as in the [coverage report](../evidence/coverage/core-coverage.md)):

| Scope | Line coverage | Branch coverage |
|---|---|---|
| domain | 98.8 % (242/245) | 95.0 % (57/60) |
| service | 98.0 % (248/253) | 96.2 % (77/80) |
| Core (domain + service), gate ≥ 80 % | 98.4 % (490/498) | 95.7 % (134/140) |

CI (GitHub Actions, `.github/workflows/ci.yml`; numbers from the Actions API on 2026-12-08):
- 262 workflow runs, 260 successful and 2 failed. All 47 runs on `main` succeeded. (After this snapshot, the run for the merge of this report failed in the Docker image job; see R-08 in section 2.)
- The two failures are recorded in [LIB-43](../evidence/ci/LIB-43-ci-failure-record.md): a genuine one (Maven download failed) and a labelled controlled exercise (broken borrowing limit caught by 6 tests).
- `main` is protected: one non-author approval, green Build & Test, branch up to date and resolved conversations. Review changed code twice before merge: the hold-expiry race in PR #34 (found and fixed in week 2) and the cancel/return race in PR #42 (week 3), each fixed with a RED/GREEN cycle.

## 7. Initial NFR checks

On 2026-12-08 NFR-01, NFR-04 and NFR-05 were checked once in the Docker Compose environment with the reference data set of S1-Q32 (5,000 titles, 12,000 copies, 2,000 active members, 3,000 active loans, 500 waiting reservations). Method, scripts and limits: [initial NFR check](../evidence/nfr/LIB-53-initial-nfr-check.md). This is an early check on one machine; the measurement for the final report is still LIB-50 (week 5).

| NFR | Threshold (from the client) | Status on 2026-12-08 |
|---|---|---|
| NFR-01 desk confirmation time | ≤ 2 s at the 95th percentile | Initial check met: 95th percentile 4 ms for lend and for return confirmations (4 librarian sessions without pause and 40 member sessions, 180 s, no failed request); client and server on the same machine |
| NFR-02 search time | ≤ 3 s at the 95th percentile | Not measured: no search page yet (LIB-70) |
| NFR-03 learning time | ≤ 30 min | Not measured; usability test planned |
| NFR-04 steps per loan | ≤ 3 steps, keyboard only | Initial check met for a loan: 3 steps without the mouse. Return and refusal also work from the keyboard; choosing a withdraw reason with the keyboard is still to be checked by hand |
| NFR-05 desk pages at 1366×768 | No horizontal scrolling | Initial check met on the sign-in, desk (empty, preview, refusal, lend and return receipts), start and my-loans pages |
| NFR-06 availability in desk hours | ≥ 99.5 % | Not measured; the health check exists (`/actuator/health`, Docker health check from LIB-46) |

The check also showed that the desk page has no link to the start page or to sign out, and the start page has no link to the desk.

## 8. Remaining scope forecast

- Open items on 2026-12-08 (Jira, excluding epics and this report): 22.
  - Week 2 and 3 labels: LIB-16 (improvement meeting 1, overdue), LIB-48 (category limits), LIB-56 (client session 2), LIB-65 (instructor access).
  - Week 4 labels: 11 items, mostly member pages (LIB-70, LIB-71, LIB-72), fines (LIB-63, LIB-64), concurrency (LIB-66) and LIB-17, LIB-41, LIB-57, LIB-67, LIB-68.
  - Week 5 and 6 labels: LIB-47, LIB-50, LIB-51, LIB-52, LIB-59, LIB-73 and the final report LIB-54.
- Throughput so far: 41 items done; 32 pull requests merged in week 2 and 13 on the first day of week 3. At that rate the product items fit into weeks 4 and 5.
- The main risk to the forecast is not code but the items that need people at the same time: client session 2 (LIB-56), the improvement meetings (LIB-16, LIB-17) and the client acceptance review (LIB-59). These have to be scheduled this week.
- Cycle time and work item age have not been recorded yet: [flow-metrics.md](../kanban/flow-metrics.md) is still empty. It will be filled from the Jira Control Chart for the improvement meeting (LIB-16).

## 9. Requirement change

[Change log](../requirements/change-log.md), from the first baseline:

- **CR-01, accepted on 2026-12-06** (decided by İsmet Özkan, requirements coordination): eleven findings of the independent review made nine rules more exact (UR-05, BR-05, BR-09, BR-11, BR-12, BR-14, BR-17, BR-18, BR-20). No rule was reversed and no code change was needed; SRS v0.3 (LIB-24, PR #23). The working assumptions it introduced are to be confirmed with the client in LIB-56.
- **Planned: borrowing limits per member category** (LIB-48). The client set one limit of 3 for every member until the Library Board ratifies category limits (session 1). The rule is already behind a policy interface with the value in configuration (R-03), which was chosen to keep this change small. It will be recorded as a change request once the client brings it.

## 10. Review and submission

- [x] Reviewed by İbrahim Yağız Gökay
- [x] Reviewed by Emir Furkan Oymak
- [x] Reviewed by İsmet Özkan

Weekly reports are not submitted separately; this report is part of the final project report submitted at the end of the project.

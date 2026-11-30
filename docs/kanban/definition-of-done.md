# Definition of Done

Status: **DRAFT v0.1** — must be agreed **before the first increment**. Record every change below.

A work item is **Done** only when:
- [ ] Acceptance criteria are met and covered by automated tests.
- [ ] Core business rules were developed test-first; RED / GREEN / REFACTOR evidence is recorded.
- [ ] The change was reviewed and approved by a member other than the author.
- [ ] `./mvnw clean verify` is green on CI (including the coverage gate on `service` + `domain`).
- [ ] Required documents are updated (SRS, traceability, change log, defect log as relevant).
- [ ] No unresolved critical defect prevents the intended use.

**Release ready** (in addition): tagged release, image built from the tagged revision, deployed to the test environment, health check UP, setup guide still valid.

## History
| Date | Change | Reason |
|---|---|---|
| | v0.1 draft | |

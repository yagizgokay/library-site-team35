# Risk register

Reviewed at every checkpoint (weeks 1–6). Likelihood/Impact: Low / Medium / High.

The initial risks come from the project proposal (LIB-11, section 7). R-08 was added from the first CI failure. Owners are proposed by coordination area (kickoff record, section 5) and confirmed in the review of this register. An owner watches the risk and its mitigation; the work itself is shared.

| ID | Risk | Owner | Likelihood | Impact | Mitigation | Status | Last reviewed |
|---|---|---|---|---|---|---|---|
| R-01 | Process evidence plus product work does not fit in six weeks | İbrahim Yağız Gökay | Medium | High | Narrow MVP, WIP limits, deferred features list, small work items; flow metrics reviewed weekly | Open | 2026-12-03 |
| R-02 | Two desks lend the same copy, or two returns race on one queue | Emir Furkan Oymak | Medium | High | Database locking decided in an architecture decision record; concurrency integration tests (LIB-31). Gap found in PR #8 review: no version or lock on `copies` yet | Open | 2026-12-03 |
| R-03 | Late requirement change (limits per user category, hold window) | İsmet Özkan | High | Medium | Limit rule behind a policy interface; values in configuration (loan periods and holidays already are, LIB-29); change log from the first baseline | Open | 2026-12-03 |
| R-04 | Scope creep (fine payments, notifications, renewals) | İsmet Özkan | Medium | Medium | Every request goes through the change log; explicit out-of-scope list | Open | 2026-12-03 |
| R-05 | Flaky time-dependent tests (due dates, hold expiry) | Emir Furkan Oymak | Medium | Medium | Time read only from the injected `Clock`; fixed clock in tests (used in `LoanServiceIT`) | Open | 2026-12-03 |
| R-06 | Simulated-client bias: the team answers its own questions | İsmet Özkan | Medium | Medium | Assumptions logged as such; independent review by the instructor or another team (LIB-24) | Open | 2026-12-03 |
| R-07 | Exposure of personal data | İbrahim Yağız Gökay | Low | High | Synthetic data only; no credentials in the repository; hashed passwords | Open | 2026-12-03 |
| R-08 | Build or test infrastructure unavailable (CI cannot download dependencies, Docker or PostgreSQL not available) | İbrahim Yağız Gökay | Medium | Low | Re-run the CI job and record the failure (LIB-43); Maven cache in CI; PostgreSQL checks can run in a throwaway container. Occurred once: CI run #50 on 2026-12-02 failed because the Maven wrapper could not download Maven; later runs passed | Open | 2026-12-03 |

## Review history

| Date | Checkpoint | Changes |
|---|---|---|
| 2026-12-03 | Week 2 | Register created from the proposal risks; R-08 added; owners proposed |

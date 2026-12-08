# LIB-43: CI failures and their diagnosis

This record covers two failed runs of the GitHub Actions pipeline (`.github/workflows/ci.yml`):

1. A **genuine** failure, which nobody caused on purpose.
2. A **controlled failure exercise**, run on a separate branch so that a failure in the tests themselves could be shown.

The genuine failure did not reach the tests, so it cannot show that test reports are published when tests fail. The controlled exercise covers that.

Pipeline order (from `ci.yml`):

- **Build & Test** runs first:
  - It runs `./mvnw -B clean verify` (unit tests, integration tests, coverage gate).
  - It uploads the test and coverage reports with `if: always()`.
  - It uploads the application jar.
- **Docker image** runs only on `main` and only after Build & Test succeeded (`needs: build-and-test`).
- **Release** runs only for a `v*.*.*` tag and only after Build & Test succeeded.

## 1. Genuine failure: the Maven download failed

| | |
|---|---|
| Run | [46963347765](https://github.com/yagizgokay/library-site-team35/actions/runs/46963347765), 2026-12-02 20:26 UTC, push to `feature/LIB-29-lend-available-copy` |
| Commit | `a029619` "LIB-29: Record TDD cycle 5 evidence and AI usage" (documentation only) |
| Failed step | Build, unit + integration tests, coverage gate |
| Log | [LIB-43-genuine-failure.txt](LIB-43-genuine-failure.txt) |

**Symptom.** The step ended after less than a second, with:

```
wget: Failed to fetch https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.9/apache-maven-3.9.9-bin.zip
##[error]Process completed with exit code 1.
```

**Diagnosis.**
- `./mvnw` is the Maven Wrapper in `only-script` mode (`.mvn/wrapper/maven-wrapper.properties`). On a fresh runner it first downloads the Maven 3.9.9 distribution from Maven Central, and that download failed. No Java code was compiled and no test ran.
- The commit changed only documentation.
- The previous run (`e83e2f1`, run 46962801856, 20:23 UTC) and the next run (`f72de7e`, run 46964118779, 20:30 UTC) used the same wrapper settings, and both were green.
- The cause was therefore a temporary network or Maven Central problem on the runner, not a defect in the project.

**Corrective action.** No code change was needed. The next push to the branch, `f72de7e` four minutes later, ran green ([run 46964118779](https://github.com/yagizgokay/library-site-team35/actions/runs/46964118779)).

**What ran after the failure:**
- *Upload application jar*: **skipped**.
- *Docker image* job: **skipped**.
- *Upload test and coverage reports* ran (`if: always()`), but there were no reports to upload because no test had run.

**Possible follow-up (not done here).** Caching `~/.m2/wrapper` in the workflow would let a run reuse the Maven distribution when Maven Central cannot be reached. This is a team decision, so it is noted here only.

## 2. Controlled failure exercise: a broken borrowing limit

> **This was a controlled exercise, not a genuine failure.** The fault was introduced on purpose on the separate branch `ci/LIB-43-controlled-failure`. That branch is never merged.

| | |
|---|---|
| Broken commit | `fee2f0e` (tag `ci/LIB-43-broken`): `SameLimitForEveryMember.limitFor` returns `limit + 1`, so every member may borrow 4 copies instead of 3 (BR-02, S1-Q09) |
| Failed run | [48124305939](https://github.com/yagizgokay/library-site-team35/actions/runs/48124305939), 2026-12-08 |
| Log | [LIB-43-controlled-failure.txt](LIB-43-controlled-failure.txt) (Maven failure summary to the end of the step) |
| Corrective commit | `d882143` "LIB-43: fix the controlled CI failure - restore the borrowing limit check" (reverts `fee2f0e`) |
| Green run after the fix | [48124594958](https://github.com/yagizgokay/library-site-team35/actions/runs/48124594958) |

**Symptom.**
- All 32 unit tests passed.
- The integration tests ended with `Tests run: 116, Failures: 6`. The six failures are:
  - `CirculationAcceptanceIT` (2)
  - `ConcurrentLoanIT.twoDesksLendingToAMemberWithOneFreeSlotGiveAtMostOneLoan` (all 5 repeats: `Expected size: 3 but was: 4`)
  - `DeskOperationsIT` (1)
  - `LoanServiceIT.memberAtTheLimitIsRefusedAndNothingChanges` (1)
  - `DeskPageIT` (1)
- Every failure was an assertion about the limit of 3 (`expected value: 3`, `Expecting code to raise a throwable`).
- Failsafe's `verify` goal failed the build with "There are test failures".

**Diagnosis.** All failing tests check the borrowing limit through the service, the desk page or the acceptance workflow. The only change in the commit is the limit policy. The cause is the deliberate `limit + 1`.

**Corrective action.** `d882143` restores `return limit;`. The run after it was green: Build & Test succeeded and the jar was uploaded.

**What ran after the failure (run 48124305939):**

| Step / job | Result |
|---|---|
| Build, unit + integration tests, coverage gate | failure |
| Upload test and coverage reports (`if: always()`) | **success**: artifact `test-reports-fee2f0e…`, 186 084 bytes: the upload paths are the Surefire, Failsafe and JaCoCo report folders |
| Upload application jar | **skipped**: no jar is published from a failed build |
| Docker image | **skipped** |
| Release | **skipped** |

After the fix (run 48124594958), both artifacts were published: `test-reports-d882143…` (579 682 bytes, now with the JaCoCo report) and `library-site-d882143…` (the jar). Docker image and Release were skipped there too, because they run only on `main` and on release tags.

**Limitation.** On a feature branch, the Docker image and Release jobs are skipped by their branch and tag conditions anyway. The exercise therefore proves directly that the jar upload is blocked by the failure. The two jobs are blocked through `needs: build-and-test`, which can be read in `ci.yml` but was not triggered on `main` here: a broken commit is never pushed to `main`.

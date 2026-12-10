# Fault injection (LIB-51)

Date: 2026-12-10 · Done by: İsmet Özkan · Code under test: `main` at `bb8eb22` (after LIB-41)

## How it was done

- **Isolated working copy:** a separate `git worktree` of `main`, outside the project folder. Each fault was applied there, and the copy was reset with `git checkout -- .` before the next one. The project checkout and `main` were never changed.
- **Faults:** 13 small changes to the main business rules, one at a time.
  - Each change is defined in [faults.py](fault-injection/faults.py).
  - Each exact diff is in [faults.patch](fault-injection/faults.patch).
- **Test runs:** the whole suite (40 unit and 270 integration tests) ran once for every fault on H2: `./mvnw -B clean verify -Djacoco.skip=true -Dmaven.test.failure.ignore=true`. The ignore flag let the run go on after the first failing test, so every detecting test was recorded.
  - The test counts for each fault are in [summary.txt](fault-injection/summary.txt).
  - A fault counts as **detected** when at least one test fails because of it. No fault caused a compile error.

## Results

| Fault | Rule | Change | Detected by |
|---|---|---|---|
| F01 | BR-09 queue order | Waiters served newest first | `ReturnAllocationIT.theOldestWaiterGetsTheReturnedCopyForThreeDays` |
| F02 | BR-10 tie-break | Of two reservations made at the same moment, the later id served first | `ReturnAllocationIT.reservationsMadeAtTheSameMomentAreServedInTheOrderTheyWereStored` |
| F03 | BR-02 borrowing limit at the desk | `active >= limit` → `active > limit` (off by one) | `LoanServiceIT.memberAtTheLimitIsRefusedAndNothingChanges`; `ConcurrentLoanIT.twoDesksLendingToAMemberWithOneFreeSlotGiveAtMostOneLoan` (all 5 repetitions); `CirculationAcceptanceIT.aLoanBeyondTheBorrowingLimitIsRefused` |
| F04 | S1-Q17 limit for a waiter who would get a returned copy | `count < limit` → `count <= limit` (off by one) | **Not detected** (see below). Now detected by the new `ReturnAllocationIT.aWaiterAtTheBorrowingLimitWithOtherTitlesIsSkipped` |
| F05 | BR-14 hold valid exactly at its deadline | Expiry also takes holds whose deadline is now | `HoldExpiryIT.aHoldIsStillValidExactlyAtItsDeadline` |
| F06 | BR-14 exam period includes its last day | `!day.isAfter(to)` → `day.isBefore(to)` (off by one) | `HoldWindowPolicyTest.theFirstAndLastDaysOfTheExamPeriodAreInside` |
| F07 | BR-14 hold window length | 72 h and 48 h swapped | 13 tests, including `HoldWindowPolicyTest` (4), `HoldWindowPolicyConfigIT`, `ReturnAllocationIT.theOldestWaiterGetsTheReturnedCopyForThreeDays`, `HoldExpiryIT`, `ReservationCancelIT`, `DeskPageIT`, `CirculationAcceptanceIT` |
| F08 | S1-Q15 ceiling of 5 open reservations | `open >= 5` → `open > 5` (off by one) | `ReservationServiceIT.aMemberWithFiveOpenReservationsCannotReserveAndNothingChanges`; `ConcurrentReservationIT.twoReservationsAtOnceForAMemberWithFourOpenGiveAtMostFive` (all 5 repetitions); `CatalogueReservePageIT.aSixthOpenReservationIsRefusedInPlainWordsAndChangesNothing` |
| F09 | BR-11 grace period | One day more charged (off by one) | 15 tests, including `FinePolicyTest` (4), `FinePolicyConfigIT`, `OverdueFineIT`, `UnpaidFineThresholdIT` (2), `DeskOperationsIT`, `DeskPageIT` |
| F10 | BR-11 cap per item | Cap ignored | `FinePolicyTest.theFineNeverExceedsTheCapOfTheCategory`; `FinePolicyConfigIT.shippedTariffGivesEachCategoryItsRateGraceAndCap` |
| F11 | BR-05 unpaid-fine threshold (0 TL) | `> threshold` → `>= threshold`, so a balance of 0 TL blocks (off by one) | 69 integration tests fail or error, for example `UnpaidFineBlockPolicyConfigIT.shippedThresholdBlocksAnyUnpaidFine`, `LoanServiceIT.memberBelowTheLimitCanBorrow`, `CirculationAcceptanceIT` (3) |
| F12 | S1-Q35 due day moved past every closed day | `while` → `if`: a due Sunday followed by a holiday stays on the holiday | `LoanPeriodPolicyTest.dueDateOnASundayBeforeAHolidayMovesPastBoth` |
| F13 | LIB-34 waiter who already has the title on loan is skipped | Check removed | `ReturnAllocationIT.aWaiterWhoAlreadyHasTheTitleOnLoanIsSkipped` |

**12 of 13 faults were detected by the existing tests.**

## Undetected fault F04 and the new test

**Why it was missed.** `ReturnAllocationIT.aWaiterAtTheBorrowingLimitIsSkippedAndKeepsTheirPlace` is meant to test the waiter's borrowing limit. Its waiter has three loans, but all three are copies of the reserved title. LIB-34 later added the rule "a waiter who already has the title on loan is skipped", and that rule now skips this waiter whether or not the limit check works. With F04 in place the test still passed, so no test checked the limit on its own.

**New test.** `ReturnAllocationIT.aWaiterAtTheBorrowingLimitWithOtherTitlesIsSkipped`:
- the first waiter has three loans of **other** titles, so is at the limit of 3 (S1-Q17);
- the returned copy must go to the second waiter;
- the first waiter must stay WAITING and keep queue place 1.

The old test also has a comment now saying that it covers the LIB-34 rule as well.

**Evidence.**
- With F04 injected, the new test fails on its assertion (`expected: READY but was: WAITING`): [F04-new-test-with-fault.txt](fault-injection/F04-new-test-with-fault.txt).
- On the correct code, `ReturnAllocationIT` passes (13 tests): [F04-new-test-correct-code.txt](fault-injection/F04-new-test-correct-code.txt).

No production code changed. The new test guards behaviour that already worked.

## Restored and green

- The working copy was reset after each fault, and the correct implementation on this branch is unchanged from `main`.
- With the new test, `./mvnw clean verify` passes on H2 and on PostgreSQL 16 (40 unit tests and 271 integration tests, coverage gate met).

## Observations

- Every off-by-one fault was detected except F04. The boundary tests written test-first (limit, ceiling, grace period, threshold, hold deadline) caught their faults.
- F06 (exam period last day) and F12 (Sunday followed by a holiday) are each caught by only one unit test, and no integration test covers them. They are detected, so no test was added. A change to `ExamPeriod` or `LoanPeriodPolicy` should still keep those unit tests.
- Lesson from F04: when a new rule is added (here LIB-34), an older test can start passing for the new reason instead of the one it was written for. That is how this test lost its purpose without anyone noticing.

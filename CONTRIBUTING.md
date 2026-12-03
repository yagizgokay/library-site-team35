# Working agreement

Status: **v1.0** — agreed by all three members at the kickoff meeting on 2026-12-01 (LIB-12, [kickoff record](docs/meetings/2026-12-01-kickoff.md)). Record later changes in the history at the bottom.

## 1. Identity

- Each member commits from their **own machine with their own Git identity** (`git config user.name` / `user.email` matching their GitHub account). Contribution must be attributable.
- If you use generative AI, record it in [docs/ai-usage.md](docs/ai-usage.md). You must be able to explain every line you submit.

## 2. Branches and commits

- One short-lived branch per Jira work item: `feature/LIB-<n>-<short-slug>` (bugs: `fix/LIB-<n>-<slug>`).
- Commit subject starts with the item ID: `LIB-12: RED - reject loan at borrowing limit`.
- `main` is protected: pull request required, **1 approval from a non-author**, CI must pass. Nobody pushes directly to `main`.
- Merge with a merge commit (no squash), so RED/GREEN/REFACTOR commits stay in history.

## 3. TDD for core business rules (service + domain)

1. **RED** — write only the test for the missing behaviour. Run it and confirm it fails **with an assertion failure** (a compile error or environment error is not a valid RED; create a stub that compiles first).
   ```bash
   ./mvnw test -Dtest=LoanServiceTest 2>&1 | tee docs/evidence/tdd/LIB-12-red.txt
   git add -A && git commit -m "LIB-12: RED - reject loan at borrowing limit"
   git tag tdd/LIB-12-red
   ```
2. **GREEN** — minimal code to pass. Save output to `docs/evidence/tdd/LIB-12-green.txt`, commit `LIB-12: GREEN - ...`, tag `tdd/LIB-12-green`.
3. **REFACTOR** — improve while tests stay green; commit `LIB-12: REFACTOR - ...`, or write in the PR why no refactoring was needed.
4. Add a row to [docs/tdd-evidence.md](docs/tdd-evidence.md).

Push tags: `git push origin --tags`. RED commits stay on the feature branch; `main` always passes.

## 4. Reviews

- Reviewer: any available member who is not the author, oldest item in Review first.
- Comment on behaviour, requirements, tests or maintainability. A bare "LGTM" is weak evidence.
- For significant items, copy the review into `docs/reviews/LIB-<n>.md` using [the template](docs/reviews/TEMPLATE.md).

## 5. Data and secrets

No credentials or real personal data in the repository. Synthetic seed data only.

## History

| Date | Change | Agreed by |
|---|---|---|
| | v0.1 draft created | |
| 2026-12-01 | v1.0 agreed at the kickoff meeting (LIB-12); no changes to the draft | İbrahim Yağız Gökay, Emir Furkan Oymak, İsmet Özkan |

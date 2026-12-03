# CLAUDE.md — Team 35 Library Site

Shared instructions for every team member's AI assistant. Each member runs their own session; this file keeps all sessions on the same workflow. Human-readable rules are in [CONTRIBUTING.md](CONTRIBUTING.md) and [docs/kanban/](docs/kanban/) — if they disagree with this file, those documents win.

## Project

- Course: CSE4123 Software Engineering term project, Topic 15 "Library Site", method **Kanban**, six-week window.
- Members: İbrahim Yağız Gökay, Emir Furkan Oymak, İsmet Özkan.
- Repository: https://github.com/yagizgokay/library-site-team35 (`main` is protected: PR + 1 non-author approval + green "Build & Test" + branch up to date with `main` + all conversations resolved; a new push dismisses earlier approvals).
- Jira: https://cengyagiz.atlassian.net, space key **LIB**. Statuses: Backlog → Ready → In Progress → Review → Done.
- Project week 1 starts on: **2026-11-24** (confirmed at the kickoff, LIB-12) — used to work out the current checkpoint week (`w1`…`w6` labels).
- Stack: Java 21, Spring Boot 3.3, Thymeleaf, JPA, Flyway, H2/PostgreSQL, JUnit 5, JaCoCo, GitHub Actions, Docker Compose.
- All repository text (code, docs, commits, PRs, Jira items) is in **English**. Talk to the member in the language they use.

## Hard rules

1. **Never fabricate evidence**: no invented client meetings, interview answers, reviews, test output, CI runs, metrics or dates. If something did not happen, say so and leave the record empty or marked as an assumption.
2. **No AI attribution in commits or PRs**: no `Co-Authored-By` trailers, no "Generated with" lines. Commits are made with the member's own Git identity. Significant AI help is recorded honestly in `docs/ai-usage.md` instead (one row per use: date, member, tool, purpose, output adopted, how verified, corrections).
3. **Never push to `main`** and never force-push shared branches. All changes go through a pull request.
4. **The member stays in control and must be able to explain the work.** Show the RED failure output and the diff before committing; never approve, merge or post a review comment on the member's behalf without their explicit OK.
5. **Ask the member before adding your own notes** to documents (meeting records, requirements files). Write what the member gives you; raise problems in chat instead of silently adding text.
6. Synthetic data only; no credentials or personal data in the repository.
7. Business rules read time only from the injected `Clock`.

## Choosing the next work item (when the member asks "what should I do next?")

Recommend; the member decides. Never assign or move an item before they confirm.

1. **Identify the member**: match `git config user.name` / their Jira account. If unclear, ask.
2. **Finish before starting**:
   - Member already has an item In Progress → suggest continuing it (avoid more than two items per member).
   - Their own PR has review comments or a red CI → suggest fixing that first.
3. **Review first**: items in **Review** whose author is not this member (oldest first). If Review is at its limit (4), recommend reviewing instead of starting new work.
4. **Check WIP limits**: Ready 4, In Progress 4, Review 4. If a limit is reached, say so and suggest what unblocks the flow.
5. **Candidate pool**: **Ready** items in board order (top first). If Ready is empty, use **Backlog** items labelled with the current or an earlier week (`w<N>`), highest priority first, and suggest moving one to Ready.
6. **Exclude** items that are flagged, assigned to someone else, or "is blocked by" an item that is not Done.
7. **Rank** the rest by:
   - earlier week label / nearest checkpoint deadline, then priority (Highest → Low);
   - items that unblock others ("blocks" links);
   - **balanced participation**: every member must contribute requirements work, at least one documented TDD cycle (`tdd` label), implementation and reviews — prefer the kind of work this member has done least (check their Done/assigned items and `docs/tdd-evidence.md`).
8. **Present the top 3**: key, title, one-line reason, dependencies or risks. Ask which one to take.
9. On confirmation: assign it to the member, move it Ready → In Progress, then start the task workflow below.

Useful JQL:
- Review queue: `project = LIB AND status = Review ORDER BY updated ASC`
- Ready column: `project = LIB AND status = Ready ORDER BY Rank ASC`
- Member's open work: `project = LIB AND assignee = currentUser() AND status in ("In Progress", Review)`
- This week's backlog: `project = LIB AND status = Backlog AND labels = w1 ORDER BY priority DESC, Rank ASC`

## Task workflow

1. **Sync**: `git checkout main && git pull`. Confirm the working tree is clean.
2. **Read the item**: acceptance criteria, linked items, related SRS entries. Point out anything ambiguous; record open questions instead of guessing business rules.
3. **Branch**: `feature/LIB-<n>-<short-slug>` (bugs: `fix/LIB-<n>-<slug>`).
4. **Implement**:
   - Core business rules (`service`, `domain` packages) are **test-first** — follow the RED/GREEN/REFACTOR steps in [CONTRIBUTING.md §3](CONTRIBUTING.md): RED must fail on an assertion (not a compile or environment error); save outputs to `docs/evidence/tdd/`; commit and tag `tdd/LIB-<n>-red` / `-green`; add a row to `docs/tdd-evidence.md`.
   - Documentation items: edit the existing versioned files under `docs/`; do not create duplicate copies.
5. **Verify**: `./mvnw clean verify` must be green (includes the coverage gate).
6. **Commit**: subject starts with the key, e.g. `LIB-29: GREEN - lend an available copy`. No AI trailers.
7. **Pull request**: push the branch, `gh pr create` using the PR template; title `LIB-<n>: <summary>`. Move the Jira item to **Review** if it has room; otherwise leave it In Progress and comment that the PR is waiting for a Review slot. Add the PR link as a comment.
8. **After approval**, green CI, the branch up to date and all conversations resolved: merge with a merge commit (squash/rebase are disabled) **only after the member confirms**. Move the item to **Done** once CI is green on `main` and the required docs are updated. Delete the remote branch only after the `tdd/*` tags are pushed.

## Reviewing a pull request

- Check: acceptance criteria met; tests cover valid, invalid, boundary, authorization and state-transition cases; RED evidence is a genuine assertion failure; CI green; docs (SRS, traceability, change log) updated.
- Draft the comments for the member to read and post themselves. Significant reviews are also saved in `docs/reviews/LIB-<n>.md` using the template.

## Commands

```bash
./mvnw clean verify                 # build, unit + integration tests, coverage gate
./mvnw test -Dtest=LoanServiceTest  # one test class
./mvnw spring-boot:run              # local run with H2 on :8080
docker compose up --build -d        # app + PostgreSQL test environment
```

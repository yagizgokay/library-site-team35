# LIB-50 NFR measurement (2026-12-10)

Measurement of the non-functional requirements NFR-01 to NFR-06 ([SRS section 7](../../requirements/srs.md)). It repeats and extends the initial check of LIB-53 ([LIB-53-initial-nfr-check.md](LIB-53-initial-nfr-check.md)), now that the catalogue search page (LIB-70), the hold shelf, member reservations and fine clearing exist.

| NFR | Threshold | Result | Status |
|---|---|---|---|
| NFR-01 desk confirmation | p95 ≤ 2 s | p95 0.74 s and 0.83 s (two paced runs), 9 ms (stress run) | **Met** in all three runs |
| NFR-02 catalogue search | p95 ≤ 3 s | p95 of all searches 2.60 s and 1.84 s (paced), 1.35 s (stress); searches that match every title: p95 3.66 s and 2.55 s (paced) | **Met** for the search mix below; **not met** in one of two paced runs for searches that match all 5,000 titles |
| NFR-03 learning time | ≤ 30 min | not measured | **Not measured**: left as a limitation by team decision (2026-12-11, below); [test plan](LIB-50/nfr-03-usability-test-plan.md) ready |
| NFR-04 steps and keyboard | ≤ 3 steps, Tab and Enter | 3 steps for a loan; lend, return and withdraw reachable with Tab and Enter; a withdraw reason chosen by typing its first letter (recheck below) | **Met**; the arrow keys in the reason list were not confirmed |
| NFR-05 no horizontal scrolling | none at 1366×768 | none on 21 pages and states | **Met** for the pages and states checked |
| NFR-06 availability | ≥ 99.5 % in desk hours | 211 of 211 checks UP (100 %) on Fri 2026-12-11, 08:30–12:00 (run below) | **Met** for this sample; a 3.5-hour run of the test environment, not a full desk day |

## Environment

| | |
|---|---|
| Code | `main` at `ca74a64` (after PR #66) |
| Deployment | `docker-compose.yml` of the repository, project name `lib50nfr`, `postgres:16` (16.16), profiles `postgres,seed` |
| App image | `library-site:lib50-nfr`: the jar built on the host with `./mvnw -o package -DskipTests` from `ca74a64`, put in the same runtime stage as the repository `Dockerfile` (`eclipse-temurin:21-jre`). The repository `Dockerfile` was not used to build it: its build stage stopped for more than 12 minutes in `dependency:go-offline` and was cancelled. The jar and the runtime are the same; only where the jar was compiled differs. |
| Host | Apple M3 laptop, macOS 27.0.1; Docker 29.9.3 (linux/aarch64) with 8 CPUs and 7.7 GiB memory |
| Client | the load script ran on the same machine as the containers, so network time is not included |

## Data

The seed data (LIB-28) plus [LIB-53/reference-data.sql](LIB-53/reference-data.sql), the reference data set of S1-Q32. Counts read from the database after loading: 5,000 titles, 12,000 copies, 2,000 active members, 3,000 active loans, 500 waiting reservations (on 500 titles). All data is synthetic.

## NFR-01 and NFR-02: load runs

Script: [LIB-50/nfr_load.py](LIB-50/nfr_load.py) (Python standard library only), based on the LIB-53 script. Workload of S1-Q31, at the same time:

- **4 librarian sessions** repeat lend preview, lend confirm, return confirm with the copies and members of [LIB-53/pairs.csv](LIB-53/pairs.csv). In the paced runs each session waits 5 s before each step (one lend and return about every 15 s per desk). The 5 s is a team choice; the client gave no desk rate. The stress run has no pause, as in LIB-53.
- **40 member sessions** (`ref.m1001`…`ref.m1040`) repeat, with a 1 s pause: own loans page, start page, catalogue search. The search text rotates through four kinds, one quarter each (team choice; the client gave no search mix):
  - `search isbn`: one ISBN, for example `REF-01234` (one title);
  - `search title`: `Reference Title n` with a four-digit n (one title);
  - `search author`: `Synthetic Author n` (about 7 titles);
  - `search broad`: `Synthetic`, which matches every one of the 5,000 reference titles. This is the worst case: a single common word.
- A request counts as failed if it raises an error or the page lacks the expected text ("Lent ", "Returned ", "Confirm loan", or the end of the page). Times are from sending the request to receiving the whole page, after the redirect of a confirmation (LIB-68).
- 30 s warm-up, not counted.

| Run | Time (UTC) | Desk pause | Measured | Summary |
|---|---|---|---|---|
| A, paced | 11:22:32–11:33:12 | 5 s | 600 s | [run-a-paced-summary.txt](LIB-50/run-a-paced-summary.txt) |
| B, stress | 11:33:26–11:36:57 | none | 180 s | [run-b-stress-summary.txt](LIB-50/run-b-stress-summary.txt) |
| C, paced (repeat of A) | 11:37:06–11:47:47 | 5 s | 600 s | [run-c-paced-repeat-summary.txt](LIB-50/run-c-paced-repeat-summary.txt) |

No request failed in any run. After the runs the database was consistent: 9,000 available and 3,000 loaned copies, 3,000 active loans (the reference loans only), no fines.

### NFR-01: lend and return confirmations together

| Run | Confirmations | p95 | Above 2 s | Max |
|---|---|---|---|---|
| A, paced | 311 | 742 ms | 3 (1.0 %) | 2,284 ms |
| B, stress | 104,589 | 9 ms | 0 | 1,427 ms |
| C, paced | 311 | 832 ms | 2 (0.6 %) | 3,364 ms |

**Result:** met in all three runs.

### NFR-02: all searches together, and per kind

| Run | Searches | p95 all | Above 3 s | p95 without broad | p95 broad only |
|---|---|---|---|---|---|
| A, paced | 6,551 | 2,599 ms | 204 (3.1 %) | 329 ms | 3,660 ms |
| B, stress | 2,164 | 1,345 ms | 1 | 16 ms | 1,880 ms |
| C, paced | 6,853 | 1,844 ms | 42 (0.6 %) | 369 ms | 2,549 ms |

**Result:** met for the search mix above in all three runs. A search that matches every title took a median of 1.3–1.5 s and a p95 of 2.5–3.7 s in the paced runs, so for that kind of search the threshold was missed in run A. The p95 of all searches depends on how many broad searches the mix contains; the mix is a team choice.

### Observations

- **Why broad searches are slow** (read from the code, not measured separately): for every matching title, `CatalogueService` runs separate queries for the available copies, the total copies and, when none is available, the earliest due date. `CatalogueController` then renders every title on one page. A search matching 5,000 titles therefore runs on the order of 10,000–15,000 queries and returns a page with 5,000 rows. There is no limit or paging.
- **Broad searches slow the desk down.** In the paced runs, where 40 member sessions search all the time, the p95 of desk confirmations was about 0.7–0.8 s against a median of 12–16 ms; in LIB-53, without searches, it was 4 ms. A likely cause is that the long searches hold database connections while desk requests wait for one; this was not verified (the connection pool size is the Spring Boot default).
- Run B (stress) had faster broad searches than runs A and C. The order of the runs (B after A, with a warmed-up application) may explain part of it; the runs do not show it.

### Limits

- Client and server on one machine: no network time; the load script uses CPU on the same machine as the server.
- One machine and one day. A run from a second machine (LIB-53 suggestion) was not done.
- The desk pause, the search mix and the share of broad searches are team choices, not client figures.

## NFR-04: steps per loan and keyboard use

Inspected by Claude Code (AI tool used by İbrahim Yağız Gökay, see [ai-usage.md](../../ai-usage.md)) in the built-in browser of the Claude desktop app at 1366×768, signed in as `librarian1`, with key presses only (Tab, Enter, typing):

1. The desk page opens with the focus in **Copy barcode** of the lend form. Typed `REF-C09001`, Tab, typed `ref.m1451`, Enter.
2. The preview showed the member (1 of 3 items on loan, unpaid fines 0.00 TL), the title, the copy state and the due date. The focus was on **Confirm loan**.
3. Enter. The receipt read "Lent Synthetic Reference Title 4007 (REF-C09001) to Synthetic Member 1451. Due back on 2026-12-24." and the focus was back in **Copy barcode**.

**Result:** a loan takes 3 steps without the mouse.

- **Return:** Tab 3 times to the return form's **Copy barcode**, typed `REF-C09001`, Enter: "Returned Synthetic Reference Title 4007 (REF-C09001). Put the copy back on the open shelf." The focus stayed in the return field.
- **Withdraw:** Tab twice to the withdraw form's **Copy barcode**, typed `REF-C09002`, Tab to **Reason**. Pressing the Down arrow did not change the selection in this browser, the same as in LIB-53. The reason was then set with the browser tool's form input, Tab to **Withdraw**, Enter: "Withdrew Synthetic Reference Title 4008 (REF-C09002): damaged." Choosing a reason with the keyboard still needs a check by a person in a normal browser; it is not counted as a failure.
- **Withdraw, recheck (2026-12-10, evening):** repeated by the same AI tool in the same built-in browser, on `main` at `f06c4d1` (after the LIB-73 layout and LIB-77 to LIB-79), image `library-site:lib50-main-f06c4d1` built the same way as above, same database. Focus in the withdraw form's **Copy barcode**, typed `REF-C09003`, Tab to **Reason**. Down arrow (twice), and Space followed by Down and Enter, did not change the selection. Typing `d` selected **Damaged**. Tab to **Withdraw**, Enter: "Withdrew Synthetic Reference Title 4009 (REF-C09003): damaged." A reason can therefore be chosen with the keyboard only. Whether the arrow keys work in a normal browser was not checked; the failure may come from how the browser tool sends key presses to the list. The pane was narrower than 1366 px in this recheck.
- Tab order on the desk page: Hold shelf link, lend barcode, member, Preview, return barcode, Record return, withdraw barcode, reason, Withdraw, fines member, Show unpaid fines.

## NFR-05: no horizontal scrolling at 1366×768

For each page or state the document width (`scrollWidth`) was compared with the window width (`clientWidth`) at 1366×768. The states reached with a form were rendered from the server's answer in a hidden 1366×768 frame of the same page.

| Page or state | scrollWidth / clientWidth |
|---|---|
| Desk, empty | 1366 / 1366 |
| Desk, lend preview | 1366 / 1366 |
| Desk, lend receipt | 1366 / 1366 |
| Desk, return receipt | 1366 / 1366 |
| Desk, withdraw receipt | 1366 / 1366 |
| Desk, refused loan (withdrawn copy) | 1366 / 1366 |
| Desk, withdraw refused (already withdrawn) | 1366 / 1366 |
| Desk, return of an unknown barcode | 1366 / 1366 |
| Desk, fines of a member without fines | 1366 / 1366 |
| Hold shelf (empty) | 1366 / 1366 |
| Start page, librarian | 1366 / 1366 |
| Start page, member | 1366 / 1366 |
| My loans with a waiting reservation (`ref.m1495`) | 1366 / 1366 |
| Catalogue, no search | 1366 / 1366 |
| Catalogue, one title | 1366 / 1366 |
| Catalogue, author (7 titles) | 1366 / 1366 |
| Catalogue, no match | 1366 / 1366 |
| Catalogue, all 5,000 titles (librarian) | 1351 / 1351 (vertical scroll bar only) |
| Catalogue, all 5,000 titles (member) | 1351 / 1351 (vertical scroll bar only) |
| Catalogue, one title (member) | 1366 / 1366 |
| Sign-in page | 1366 / 1366 |

**Result:** no horizontal scrolling on any page or state checked. Not reached: the fine preview and clearing with an unpaid fine (the reference data has no fines) and the hold shelf with ready holds.

## NFR-03: not measured

- **NFR-03** needs people who have not used the system; the team members built it and cannot take part. The plan, tasks and record sheet are in [LIB-50/nfr-03-usability-test-plan.md](LIB-50/nfr-03-usability-test-plan.md). The number of participants is still open.
- **Card dry run (2026-12-11):** after LIB-80 (#84), all five cards were tried by a team member as librarian1 on a fresh test environment (`main` at `bf50af4`, with [nfr-03-task-data.sql](LIB-50/nfr-03-task-data.sql)); T1–T5 completed, T3 with the new Cancel button on the hold shelf. This checks the cards and the data, not the learning time.
- **Decision (2026-12-11):** the usability test is not run within the project. NFR-03 stays not measured and is reported as a limitation in the final report (LIB-54, section 6). The test plan, task data and cards stay ready for a later run. Proposed by İbrahim Yağız Gökay in LIB-50; the approval of the pull request that records it stands for the other members' agreement.

## NFR-06: availability run (2026-12-11)

- **Set-up:** the Docker Compose test environment (app and PostgreSQL 16) on the laptop, app on port 8090, image `library-site:lib50-main-f06c4d1` built from `main` at `f06c4d1` (no change under `src`, `pom.xml` or the Docker files on `main` since then). [LIB-50/health_monitor.py](LIB-50/health_monitor.py) checked `/actuator/health` every 60 s.
- **Run:** 03:18–12:00 Istanbul time, 523 checks, all UP, no gap without a check. Only the 211 checks in desk hours (Fri 08:30–12:00) count; the night checks are in the data but not in the result. Neither container restarted during the run.
- **Result:** 211 of 211 desk-hour checks UP = 100 %, threshold ≥ 99.5 %. Data: [LIB-50/nfr06-2026-12-11.csv](LIB-50/nfr06-2026-12-11.csv); report: [LIB-50/nfr06-2026-12-11-report.txt](LIB-50/nfr06-2026-12-11-report.txt).
- **Limits:** one 3.5-hour sample of one desk day, not the full desk hours; no users and no load during the run; the health check runs on the same machine, so it shows that the app and its database answer, not that the network to the desk works.

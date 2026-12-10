# LIB-77 catalogue list: NFR-02 measured again (2026-12-10)

LIB-77 (change request CR-02) makes the catalogue open with a list of every title, 20 per page, and splits search
results into pages of 20 as well. This repeats the LIB-50 load run ([LIB-50 measurement](LIB-50-nfr-measurement.md))
with the same data and workload, and adds the list to the member mix, to check the card's criterion: with 5,000
titles, opening the catalogue and moving between pages each answer within 3 s (NFR-02).

| NFR | Threshold | Result | Status |
|---|---|---|---|
| NFR-02 catalogue | p95 ≤ 3 s | p95 of all catalogue requests 92 ms; list, first page: 59 ms; list, random page: 143 ms; search matching every title: 80 ms (LIB-50: 3.66 s and 2.55 s) | **Met**, also for searches that match every title |
| NFR-01 desk confirmation | p95 ≤ 2 s | p95 31 ms (LIB-50 paced runs: 0.74 s and 0.83 s) | **Met** |

## Environment

| | |
|---|---|
| Code | branch `feature/LIB-77-catalogue-list` at `e85385f` (LIB-77 GREEN, on top of LIB-73) |
| Deployment | `docker-compose.yml` of the repository, project name `lib77nfr`, host port 18077, `postgres:16` (16.16), profiles `postgres,seed` |
| App image | `library-site:lib77-nfr`: the LIB-50 image `library-site:lib50-nfr` (runtime `eclipse-temurin:21-jre`) with only `/app/app.jar` replaced by the jar built on the host with `./mvnw package -DskipTests` from `e85385f`. Removed after the run |
| Host | the same Apple M3 laptop as LIB-50; client and server on one machine |

## Data

The seed data (LIB-28) plus [LIB-53/reference-data.sql](LIB-53/reference-data.sql), as in LIB-50. Counts read from
the database after loading: 5,000 titles, 12,000 copies, 2,000 active members, 3,000 active loans, 500 waiting
reservations. All data is synthetic.

## Load run

Script: [LIB-77/nfr_load.py](LIB-77/nfr_load.py), a copy of the LIB-50 script with two changes:

1. The member sessions rotate through six catalogue requests instead of four, one sixth each: the four LIB-50
   searches (`search isbn`, `search title`, `search author`, `search broad` with the text `Synthetic`, which matches
   every reference title) and two new ones, `list first page` (`/catalogue`, what a member sees on opening the
   catalogue) and `list random page` (`/catalogue?page=n`, n from 2 to 250, as after Next or Previous). The list
   requests count as failed unless the page shows "Titles 1–20 of 5000" or " of 5000".
2. The sign-in check looks for "Log out". LIB-73 renamed the "Sign out" button to "Log out", so the LIB-50 and LIB-53
   scripts, which look for "sign out", no longer sign in against the current pages. The first attempt of this run
   stopped at sign-in for that reason; the LIB-50 and LIB-53 files are left as they were, because they record runs
   on older code.

Same workload as LIB-50 run A: 4 librarian sessions (lend preview, lend confirm, return confirm, 5 s pause before
each step) and 40 member sessions (own loans, start page, catalogue request, 1 s pause), 30 s warm-up not counted,
600 s measured (14:55:10–15:05:10 UTC). Summary: [LIB-77/run-a-paced-summary.txt](LIB-77/run-a-paced-summary.txt).

| Request | Count | Failed | Median ms | p95 ms | Max ms |
|---|---|---|---|---|---|
| list first page | 1,320 | 0 | 27 | 59 | 101 |
| list random page | 1,320 | 0 | 63 | 143 | 219 |
| search broad (every title) | 1,320 | 0 | 34 | 80 | 873 |
| search author (about 7 titles) | 1,280 | 0 | 24 | 46 | 316 |
| search title (one title) | 1,280 | 0 | 16 | 35 | 62 |
| search isbn (one title) | 1,320 | 0 | 11 | 26 | 62 |
| lend confirm | 160 | 0 | 21 | 28 | 34 |
| return confirm | 156 | 0 | 21 | 37 | 158 |

All 7,840 catalogue requests together: p95 92 ms, none above 3 s. All 316 desk confirmations: p95 31 ms, none above
2 s. No request failed. After the run the database was consistent: 9,000 available and 3,000 loaned copies, 3,000
active loans (the reference loans only), no fines.

**Result:** NFR-02 met for every kind of catalogue request, including the searches that match every title, which
missed the threshold in LIB-50 run A.

### Observations

- A broad search no longer renders 5,000 rows and no longer runs 10,000–15,000 queries (LIB-50 observation): each
  page reads 20 titles and their copy counts, plus one count query.
- Desk confirmations were also faster than in LIB-50 (p95 31 ms against 0.74 s). LIB-50 suggested that long
  searches held database connections while desk requests waited; with short catalogue requests the desk times are
  close to the LIB-53 run without searches. This is consistent with that explanation but was not tested separately.
- A random page deeper in the list (page 2–250) is slower than the first page (p95 143 ms against 59 ms), as the
  database skips the earlier rows; at 5,000 titles this is far below the threshold.

### Limits

- One paced run, not repeated; no stress run. The search mix and the share of list requests are team choices.
- Client and server on one machine, as in LIB-50.

## Screenshots

With the same deployment and data, [`docs/evidence/ui/catalogue-list-check.mjs`](../ui/catalogue-list-check.mjs)
signed in as `student1` and recorded the list at 1366×768 and 375×812: no sideways scrolling, no text below 4.5:1
contrast (lowest 5.91:1). Results: [`catalogue-list-results.json`](../ui/catalogue-list-results.json).

| View | What it shows | Files in `docs/evidence/ui/screenshots/` |
|---|---|---|
| Catalogue opened | "Titles 1–20 of 5000", Next only | `16-catalogue-list-*` |
| After Next | `/catalogue?page=2`, "Titles 21–40 of 5000", Previous and Next | `17-catalogue-list-page-2-*` |
| Page 9999 | the last page, "Titles 4981–5000 of 5000", no Next | `18-catalogue-list-last-page-*` |
| Second page of a search | "Titles 21–40 of 788"; Previous keeps the search (`q=Synthetic%20Author%201&page=1`) | `19-catalogue-search-page-2-*` |

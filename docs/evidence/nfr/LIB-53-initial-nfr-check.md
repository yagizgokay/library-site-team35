# LIB-53 initial NFR check (2026-12-08)

An early check of NFR-01, NFR-04 and NFR-05 ([SRS section 7](../../requirements/srs.md)) for the week 3 progress report. It does not replace the measurement planned in LIB-50: it is one short run on one machine, made before the member search page and the remaining desk features exist.

## Environment

| | |
|---|---|
| Code | branch `docs/LIB-53-week3-report`, application code identical to `main` `cbbcb44` |
| Deployment | `docker-compose.yml` of the repository, project name `lib53nfr`, app image `library-site:lib53-nfr` built from that code, `postgres:16`, profiles `postgres,seed` |
| Host | Apple M3 laptop, macOS 27.0.1; Docker 29.9.3 (linux/arm64) with 8 CPUs and 7.7 GiB memory |
| Client | the load script and the browser ran on the same machine as the containers, so there is no real network between them |

## Data

The seed data (LIB-28) plus [reference-data.sql](LIB-53/reference-data.sql), which fills the database up to the reference data set of S1-Q32. Counts read from the database after loading:

| Titles | Copies | Active members | Active loans | Waiting reservations |
|---|---|---|---|---|
| 5,000 | 12,000 | 2,000 | 3,000 | 500 (on 500 titles) |

All data is synthetic (`Synthetic Reference Title n`, members `ref.m0001`…`ref.m1994`). The members share the seed password, which is supplied through a local `.env` file and is not in the repository.

## NFR-01 desk confirmation time

Workload, following S1-Q31 (2–4 librarians, up to 40 members at the busiest time):

- 4 librarian sessions, each signed in separately, repeat without any pause: lend preview, lend confirm, return confirm. The copies and members are the 300 pairs in [pairs.csv](LIB-53/pairs.csv) (available copies of titles without reservations; members with room under the limit), 75 per session.
- 40 member sessions (`ref.m1001`…`ref.m1040`) open their loans page and the start page in turn, with a 1 s pause.
- 30 s warm-up that is not counted, then 180 s measured (18:36:38–18:40:08 UTC).
- The time of a request is measured by the client from sending the request to receiving the whole page. A confirm counts as failed if the page does not contain "Lent " or "Returned ".

Script: [desk_load.py](LIB-53/desk_load.py) (Python standard library only). Result ([load-run-summary.txt](LIB-53/load-run-summary.txt)):

| Request | Count | Failed | Median ms | 95th pct ms | Max ms |
|---|---|---|---|---|---|
| lend confirm (NFR-01) | 80,748 | 0 | 3 | 4 | 188 |
| return confirm (NFR-01) | 80,745 | 0 | 3 | 4 | 198 |
| lend preview | 80,745 | 0 | 2 | 4 | 140 |
| member page `/my/loans` | 3,560 | 0 | 5 | 15 | 192 |
| member page `/` | 3,563 | 0 | 3 | 11 | 187 |

After the run the database was consistent: 3,000 active loans (the reference loans only), 9,000 available and 3,000 loaned copies, 500 waiting reservations, no fines.

**Initial result:** the 95th percentile of both confirmations was 4 ms against the threshold of 2 s.

Limits of this result:
- Client and server share one machine, so network time is not included.
- The librarians repeat the same 300 copies, and the rate (about 900 lend and return confirmations per second together) is far above a real desk. The run shows headroom; it does not model desk behaviour.
- During the run one extra lend and return were made by hand in the browser (NFR-04 below).
- It is one run. LIB-50 should repeat it, ideally from a second machine.

## NFR-04 steps per loan and keyboard use

Inspected in a browser at 1366×768, signed in as `librarian1`, using only the keyboard:

1. The desk page opens with the focus in **Copy barcode**. Type `REF-C09000`, press Tab, type `ref.m1450`, press Enter.
2. The preview shows the member, items on loan (1 of 3), unpaid fines, title, copy state and the due date. The focus is on **Confirm loan**.
3. Press Enter. The receipt reads "Lent … Due back on 2027-01-07." and the focus is back in **Copy barcode**.

**Initial result:** one loan took 3 steps without the mouse, which meets the threshold.

Other desk actions:
- **Refused loan:** lending the same copy to `ref.m1451` showed "This loan would be refused" with the reason and no confirm button. The focus was in Copy barcode.
- **Return:** Tab 3 times to **Copy barcode** of the return form, type the barcode, press Enter. The receipt reads "Returned …" and the focus stays in the return field.
- **Withdraw:** Tab reaches the barcode field, the reason list and the Withdraw button in this order. Choosing a reason with the keyboard could not be confirmed: in the browser used for this check, the key presses did not change the selection. A person should check this by hand in LIB-50; it is not counted as a failure.
- The Tab order on the desk page is: lend barcode, member, Preview, return barcode, Record return, withdraw barcode, reason, Withdraw.

Observations (not part of an NFR):
- The desk page has no link to the start page or to sign out.
- The start page shown to a librarian has no link to the desk.

## NFR-05 no horizontal scrolling at 1366×768

For each page the document width (`scrollWidth`) was compared with the window width (`clientWidth`) in a 1366×768 browser window.

| Page or state | scrollWidth / clientWidth |
|---|---|
| Sign-in page | 1366 / 1366 |
| Desk, empty | 1366 / 1366 |
| Desk, lend preview | 1366 / 1366 |
| Desk, refused loan | 1366 / 1366 |
| Desk, lend receipt | 1366 / 1366 |
| Desk, return receipt | 1366 / 1366 |
| Start page | 1366 / 1366 |
| My loans | 1366 / 1366 |

**Initial result:** there was no horizontal scrolling on any page or state checked. The withdraw receipt and the error states of withdraw were not reached.

## Not checked

- **NFR-02 search time:** there is no search page yet (LIB-70); the search service has only been tested directly (LIB-27).
- **NFR-03 learning time:** needs a usability test with participants.
- **NFR-06 availability:** needs monitoring over desk hours.

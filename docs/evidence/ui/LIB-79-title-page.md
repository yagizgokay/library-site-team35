# LIB-79 title page: checks and screenshots

The title page at `/catalogue/{isbn}` (change request CR-04, UR-11, SR-20) follows the pre-project report's Figure 11
(Library_Site_Term_Project_Report, §5.4): back link to the catalogue, a card with a book picture, the title, "by" the
author, ISBN, Copies, Status and Next due, a Reserve button when no copy is on the shelf, and a "Copies" table with
Barcode, State and Due back. Differences from the figure: no genre tag (titles have no genre in the data model), dates
in the site's `yyyy-MM-dd` form as on every other page, and the state labels read "Available", "On loan" and "On the
hold shelf" instead of the figure's "LOANED".

Checked on 2026-12-10 by İsmet Özkan with [`title-page-check.mjs`](title-page-check.mjs) (headless Chrome, Turkish
browser language, signed in as `student1`) on the repository's `docker-compose.yml` (PostgreSQL 16, profiles
`postgres,seed`, project name `lib79ui`, removed afterwards), with the LIB-79 GREEN jar (`c1a728a`) and the session 2
demo data. Console output: [`title-page-output.txt`](title-page-output.txt); results:
[`title-page-results.json`](title-page-results.json).

| Acceptance criterion | Check | Result |
|---|---|---|
| Title, author, ISBN, copies (withdrawn not counted), "N of M available", Next due when none on the shelf | `TitlePageIT.showsTheTitleAndEachCopyThatIsNotWithdrawnWithItsStateAndDueDate`, `withNoCopyOnTheShelfThePageShowsTheNextDueDateAndAReserveButton`; screenshots 24, 25 ("2 of 3 available"; "0 of 1 available", Next due 2026-12-04) | Met |
| Copies table: barcode, state label with text, due day for a copy on loan; no member named | Same tests (Available, On loan, On the hold shelf; a withdrawn copy is not listed; the borrower's name and username do not appear); screenshot 24: SEED-0001 On loan 2026-12-22, SEED-0002 and SEED-0003 Available | Met |
| Reserve when no copy is on the shelf; back on the same page with the queue position or the refusal | `reservingFromTheTitlePageReturnsToItWithTheQueuePosition`, `aRefusedReservationIsShownOnTheTitlePageInPlainWords`; the check pressed Reserve on Synthetic Discrete Mathematics and came back to `/catalogue/9780000001006` with "You are number 1 in the queue for Synthetic Discrete Mathematics." (screenshot 26) | Met |
| Catalogue links to each title; back link; unknown ISBN shows the 404 page | `eachTitleInTheCatalogueListLinksToItsPage` (the check followed the link from the list, screenshot 23); `anUnknownIsbnShowsTheNotFoundPage` (passed already in RED, because a path with no page gave 404 before; kept as a regression guard); screenshot 27 shows "Page not found" | Met |
| No sideways scrolling at 1366×768; contrast at least 4.5:1 | 5 views at 1366×768 and 375×812: no sideways scrolling; no text below 4.5:1, lowest 5.91:1 | Met |

Noted, not changed: "Next due" is the earliest due date of a copy on loan, as in the catalogue list (SR-12), so it can
be a day in the past when that copy is overdue (2026-12-04 in screenshot 25). After reserving, the Reserve button stays,
as in the list; pressing it again is refused with "You have already reserved this title."

## Screenshots

| View | Files in `screenshots/` |
|---|---|
| Catalogue list with links to the title pages | `23-catalogue-title-links-*` |
| Title page, copies on the shelf (compare Figure 11) | `24-title-page-on-shelf-*` |
| Title page, no copy on the shelf: Next due and Reserve | `25-title-page-reserve-*` |
| After reserving from the title page | `26-title-page-reserved-*` |
| Unknown ISBN: 404 page | `27-title-page-unknown-*` |

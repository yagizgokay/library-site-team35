# LIB-78 active loans list: checks and screenshots

The active loans list for librarians at `/librarian/loans` (change request CR-03, UR-10, SR-19) follows the
pre-project report's Figure 15 (Library_Site_Term_Project_Report, §5.4): back link to the desk, "Active loans" heading,
a "Loan list" card with Due, Status, Title, Barcode, Member and Borrowed, overdue loans first. Dates use the site's
`yyyy-MM-dd` form instead of the figure's "22 Nov 2026", as on every other page. The list has 20 loans per page.

Checked on 2026-12-10 by İsmet Özkan with [`active-loans-check.mjs`](active-loans-check.mjs) (headless Chrome,
Turkish browser language, signed in as `librarian1`) on the repository's `docker-compose.yml` (PostgreSQL 16,
profiles `postgres,seed`, project name `lib78ui`, removed afterwards), with the LIB-78 GREEN jar (`3420501`).
Console output: [`active-loans-output.txt`](active-loans-output.txt); results:
[`active-loans-results-demo.json`](active-loans-results-demo.json),
[`active-loans-results-reference.json`](active-loans-results-reference.json).

| Acceptance criterion | Check | Result |
|---|---|---|
| Every ACTIVE loan with due date, "Overdue"/"On time" label, title, barcode, member, borrowed day, in library time | `ActiveLoansPageIT.listsEveryActiveLoanOverdueFirstThenByDueDateWithALabelThatSaysIt`; screenshot 20 | Met |
| Overdue first, then by due date; overdue after 23:59:59 on the due day; returned loans not listed | Same test (a loan due today is still "On time"); `aReturnedLoanIsNotListed`. With the session 2 demo data the loan of SEED-0011, due 2026-12-04, is first and labelled Overdue | Met |
| 20 per page, Previous/Next, "Loans 1–20 of N", page past the end shows the last page, message when empty | `theListShowsTwentyLoansPerPageAndAPagePastTheEndShowsTheLastPage`, `aReturnedLoanIsNotListed` ("No copies are on loan."). With the reference data: "Loans 1–20 of 3004", Next to page 2 ("Loans 21–40 of 3004"), page 9999 shows "Loans 3001–3004 of 3004" | Met |
| Librarians only; the desk links to it | `aMemberCannotOpenTheActiveLoansList` (403; passed already in RED because `/librarian/**` is librarian-only, kept as a regression guard), `theDeskLinksToTheActiveLoansList`; the check clicked "Active loans" on the desk | Met |
| No sideways scrolling at 1366×768; contrast at least 4.5:1 | 3 views at 1366×768 and 375×812: no sideways scrolling (on a phone the table scrolls inside its card, as in LIB-73); no text below 4.5:1, lowest 6.13:1 | Met |

Not a criterion, noted for NFR-01/NFR-02 context: with 3,004 active loans, one client opening page 1, 75 and 151
thirty times each took a median of 12–14 ms (max 18 ms). Each page is one query with copy, title and member plus one
count query.

## Screenshots

| View | Files in `screenshots/` |
|---|---|
| Session 2 demo data: 4 loans, the overdue one first (compare Figure 15) | `20-active-loans-*` |
| Reference data: page 1 of 3,004 loans | `21-active-loans-reference-*` |
| Page 9999: the last page | `22-active-loans-last-page-*` |

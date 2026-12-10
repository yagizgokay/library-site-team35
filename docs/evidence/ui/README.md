# LIB-73 site design: checks and screenshots

The pages now share one layout that follows the look planned in the pre-project report
(Library_Site_Term_Project_Report, §5.4, Figures 8–19): a dark top bar with the site name, icon
links for the pages of the signed-in role, the user name and Log out; white cards on a light grey
page; coloured card headers on the desk; coloured status labels that always carry their text; and a
footer. The stylesheet is `src/main/resources/static/css/site.css`, the icons are drawn for this site
in `static/img/icons.svg` (no web fonts, icon fonts or CDN), and the shared parts are in
`templates/fragments/layout.html`.

Checked on 2026-12-10 by İsmet Özkan with [`ui-check.mjs`](ui-check.mjs) against commit `72f635e`,
run locally with the `seed`
profile on H2. The script drives headless Chrome with a Turkish browser language through the Chrome
DevTools Protocol and creates the states it shows through the pages (loans, a waiting and a ready
reservation, a refused loan). Full output: [`ui-check-results.json`](ui-check-results.json),
console log: [`ui-check-output.txt`](ui-check-output.txt).

## Results against the acceptance criteria

| Acceptance criterion | Check | Result |
|---|---|---|
| Every page uses one shared layout with the top bar and footer; the top bar shows only the links allowed for the role (UR-08) | `SiteLayoutIT` (6 tests): sign-in, home, catalogue, my loans, reservation cancel, desk and hold shelf all load the stylesheet and have the top bar, `main` and footer; a member's bar has Home, Catalogue, My loans, the user name and Log out and no `/librarian/` link; a librarian's bar adds Circulation desk; the sign-in bar has no page links; the current page is marked with `aria-current="page"`; the stylesheet and icons load before sign-in. Screenshots 03 and 04 | Met |
| Copy, loan and reservation states are coloured labels with text | `StatusLabelsIT` (5 tests): On loan, Overdue, Waiting, Ready for pickup, catalogue availability (`n of m available`) and the copy state in the desk preview. Each label is the state written out; colour only supports it. Screenshots 06, 07, 08, 10, 11 | Met |
| A member opening a librarian page gets a styled 403 page with a link back home; an unknown address gets a styled 404 page | `ErrorPagesIT` (2 tests, real server and browser): status 403 and 404, the shared layout, the member's own top bar without the desk link, and a "Go to the start page" button. `templates/error.html` covers any other error. Screenshots 13 and 14 | Met |
| No desk page scrolls sideways at 1366×768 (NFR-05); no page scrolls sideways at 375 px | `scrollWidth` against `clientWidth` on 14 views at 1366×768 and 375×812: no view scrolls sideways at either size. On a phone a wide table scrolls inside its card, as in the report's Figure 18 | Met |
| All text has a contrast of at least 4.5:1; keyboard focus is clearly visible; desk functions stay usable from the keyboard only (NFR-04) | Contrast of every visible text against the colour behind it, on all 14 views at both sizes: none below 4.5:1, lowest 5.91:1. Tabbing through the desk: all 17 stops (top bar, Hold shelf, every field, the reason list and every button) show a 3 px outline (blue on the page, amber on the dark top bar). Keyboard-only loan: barcode field focused on arrival, type the barcode, Tab, type the member, Enter, then Enter on Confirm loan: "Lent Synthetic Software Engineering (SEED-0001) to Synthetic Graduate One." Screenshot 15 shows the focus ring | Met |
| Behaviour, form fields and messages do not change; all existing page and acceptance tests stay green | Field names and ids, form actions, button texts, messages and the markup that existing tests read are unchanged. The LIB-76 Cancel buttons keep their exact markup and are styled by a CSS selector. Full `./mvnw clean verify`: 40 unit and 284 integration tests green, coverage gate met; also on PostgreSQL 16 | Met |
| Checks and screenshots are saved in `docs/evidence/ui/` | This folder | Met |

## Defect found by the check

With a Turkish browser the desk preview showed the copy state label without colour. The template
lower-cased the state with the request locale, so `AVAILABLE` became the class `state-avaılable`
(dotless ı). `StatusLabelsIT.theCopyStateLabelKeepsItsColourForATurkishBrowser` reproduced it
(`tdd/LIB-73-c2-red`), and the template now maps each state to a fixed class name
(`tdd/LIB-73-c2-green`). The check script now always runs with a Turkish browser language.

## Not covered here

- Screen reader use and a person's own judgement of readability; the usability session with real
  users is NFR-03 (LIB-50, LIB-57).
- Text typed into fields (input values) and placeholder text are not part of the contrast scan;
  fields use dark text (#212529) on white.
- The client has not given a number for "clear contrast and readable font size" (NFR-05 note,
  LIB-56); WCAG 2.1 AA 4.5:1 is the team's target from the card.

## Screenshots

Each view at 1366×768 and 375×812 (full page), in `screenshots/`.

| View | Report figure | Files |
|---|---|---|
| Sign-in | Figure 8 | `01-sign-in-*` |
| Sign-in after a wrong password | – | `02-sign-in-error-*` |
| Home page of a member | Figure 9 | `03-home-member-*` |
| Home page of a librarian (adds the desk) | – | `04-home-librarian-*` |
| Catalogue after reserving a title on loan | Figure 10 | `05-catalogue-reserved-*` |
| Catalogue search with availability labels | Figure 10 | `06-catalogue-search-*` |
| My loans with a loan | Figure 12 | `07-my-loans-on-loan-*` |
| My loans with a waiting and a ready reservation | Figure 12 | `08-my-loans-reservations-*` |
| Desk after a return that sets the copy aside | – | `09-desk-return-*` |
| Desk: a refused loan with the reason | Figure 14 | `10-desk-refused-*` |
| Desk: lend preview before confirming | Figure 13 | `11-desk-preview-*` |
| Hold shelf | Figure 16 | `12-hold-shelf-*` |
| 403 for a member at the desk | Figure 17 | `13-forbidden-403-*` |
| 404 for an unknown address | – | `14-not-found-404-*` |
| Keyboard focus ring on the desk | – | `15-desk-focus-ring-1366x768.png` |

Figures 11 (item detail page) and 15 (active loans list) show pages that do not exist in the
site yet; they are outside this card.

## Running the check again

```bash
./mvnw -B package -DskipTests
SEED_PASSWORD=<any value> SPRING_PROFILES_ACTIVE=seed java -jar target/library-site-0.1.0-SNAPSHOT.jar --server.port=18073
SEED_PASSWORD=<same value> BASE_URL=http://localhost:18073 node docs/evidence/ui/ui-check.mjs
```

The database must be empty (the default in-memory H2), because the script lends and reserves the
seeded copies. Needs Node 22 and Google Chrome; nothing is downloaded.

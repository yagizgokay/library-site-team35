# NFR-03 usability test plan (LIB-50)

NFR-03 ([SRS section 7](../../../requirements/srs.md)): a new desk assistant completes every desk task without help within 30 minutes (S1-Q04, S1-Q33).

This file is the plan. The results go in the record sheet at the end, one copy per participant, filled in by the observer during the session. Nothing in the record sheet may be filled in before a session has taken place.

## Participants

- People who have not used the system before, in the role of a new desk assistant. The three team members cannot take part: they built the system.
- Number of participants: **open.** The client did not set a number (SRS NFR-03). The team decides it and writes the decision here with the date.
- Each participant is recorded by a code (P1, P2, …), not by name. Only age range and whether they have worked at a library desk before are noted.

## Environment

- The Docker Compose test environment of the repository with PostgreSQL 16 and the seed data (setup guide), on one laptop.
- A desktop browser window of 1366×768 (S1-Q34).
- Signed in as `librarian1` before the session starts, on the desk page.
- The system is reset to the seed data before each participant (setup guide, reset procedure), so every participant starts from the same state.

## Tasks

Each task is given on a printed card, one at a time, in this order. The cards name the data (barcode, member username) but not the page, button or menu to use.

| # | Task card text | Data from the seed set | Done when |
|---|---|---|---|
| T1 | "Lend copy BARCODE to member USERNAME." | an AVAILABLE copy, an eligible member | the receipt "Lent …" is shown |
| T2 | "Copy BARCODE has been brought back. Record the return." | a LOANED copy | the receipt "Returned …" is shown |
| T3 | "Member USERNAME no longer wants the copy kept for them on the hold shelf. Cancel the reservation." | a READY reservation | the reservation is gone from the hold shelf list |
| T4 | "Copy BARCODE is damaged. Take it out of circulation." | an AVAILABLE copy | the copy is shown as withdrawn with the reason |
| T5 | "Member USERNAME has paid their fine. Clear it." | a member with an unpaid fine | the fine is shown as cleared |

The observer picks the exact barcodes and usernames from the seed data before the first session and writes them here, so that every participant gets the same cards.

### Card data

Load [nfr-03-task-data.sql](nfr-03-task-data.sql) on a fresh test database before each participant (the command is at the top of the file). It leaves the seed data as it is and adds the loan of T2, the ready reservation of T3 and the unpaid fine of T5.

| # | Card text with the data |
|---|---|
| T1 | "Lend copy SEED-0002 to member graduate1." |
| T2 | "Copy SEED-0005 has been brought back. Record the return." |
| T3 | "Member academic2 no longer wants the copy kept for them on the hold shelf. Cancel the reservation." (copy SEED-0007) |
| T4 | "Copy SEED-0009 is damaged. Take it out of circulation." |
| T5 | "Member staff1 has paid their fine. Clear it." (25.00 TL for SEED-0010) |

## Procedure

1. The observer reads the same short introduction to every participant: "You are a new desk assistant at the library. Please do the tasks on these cards using the system on the screen. Think aloud if you like. We are testing the system, not you."
2. The observer starts the clock when the first card is handed over and stops it when the last task is done.
3. The observer does not help. If the participant asks for help, the observer answers only "What would you try?" and notes the request. A task the participant gives up on is marked "not completed".
4. The observer notes, per task: the time it was finished, wrong pages or buttons used, error messages shown, and help requests.
5. After the last task the participant is asked one question: "What was the hardest part?"

## Pass criterion

NFR-03 is met for a participant when all five tasks are completed without help within 30 minutes. The result names how many participants met it; it is not averaged into a single number.

## Record sheet (one per participant)

| Field | Value |
|---|---|
| Participant code | |
| Date and time | |
| Observer | |
| Age range; library desk experience (yes/no) | |
| T1 finished at (mm:ss), problems | |
| T2 finished at (mm:ss), problems | |
| T3 finished at (mm:ss), problems | |
| T4 finished at (mm:ss), problems | |
| T5 finished at (mm:ss), problems | |
| Help requests | |
| Total time; all tasks without help (yes/no) | |
| "What was the hardest part?" | |

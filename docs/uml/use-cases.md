# Use case diagram

Actors and use cases of the Library Site (UR-01–UR-11). Every user signs in first (SR-14); only librarians act at the desk (UR-08). Members see only their own data (UR-08, BR-19).

```mermaid
flowchart LR
    member["«actor»<br/>Member"]
    librarian["«actor»<br/>Librarian"]
    clock["«actor»<br/>Time<br/>(hold deadline passes)"]

    subgraph system["Library Site (system boundary)"]
        direction TB
        signIn(["UC-00 Sign in<br/>SR-14"])
        search(["UC-01 Search the catalogue<br/>UR-03, SR-12"])
        reserve(["UC-02 Reserve a title<br/>UR-04, BR-12, BR-13"])
        cancel(["UC-03 Cancel a reservation<br/>UR-04, BR-16"])
        myLibrary(["UC-04 See own loans, reservations<br/>and fine balance<br/>UR-05, UR-07"])
        lend(["UC-05 Lend a copy<br/>UR-01, FS-01, BR-01–BR-06"])
        giveBack(["UC-06 Record a return<br/>UR-02, FS-02, BR-08"])
        fine(["UC-07 Calculate a fine<br/>UR-07, BR-11"])
        allocate(["UC-08 Pass the copy to the next<br/>eligible reservation<br/>BR-09, BR-10, DT-01"])
        clearFine(["UC-09 Clear a fine<br/>UR-07"])
        withdraw(["UC-10 Withdraw a copy<br/>UR-06, BR-17, BR-18"])
        expire(["UC-11 Expire an uncollected hold<br/>BR-15"])
        activeLoans(["UC-12 See all active loans,<br/>overdue first<br/>UR-10, SR-19"])
        titlePage(["UC-13 Open a title and<br/>see its copies<br/>UR-11, SR-20"])
    end

    member --- signIn
    member --- search
    member --- reserve
    member --- cancel
    member --- myLibrary
    member --- titlePage

    librarian --- signIn
    librarian --- lend
    librarian --- giveBack
    librarian --- cancel
    librarian --- myLibrary
    librarian --- clearFine
    librarian --- withdraw
    librarian --- activeLoans

    clock --- expire

    giveBack -.->|«include»| fine
    giveBack -.->|«include»| allocate
    expire -.->|«include»| allocate
    cancel -.->|«include» if READY| allocate
    reserve -.->|«extend» from the title page| titlePage
```

Notes
- UC-05 "Lend a copy" also covers collecting a held copy: only the member whose READY reservation holds the copy can borrow it, and that loan fulfils the reservation (BR-01, DT-01).
- UC-04 for a librarian means seeing a member's fine balance at the desk (UR-07, FS-01 preview); a member sees only their own (UR-08).
- UC-07 is included only when the returned copy was overdue (BR-11). UC-08 gives the copy to the earliest eligible WAITING reservation, or puts it back on the shelf.
- UC-11 is started by time, not by a person. Whether a scheduled check or a check on the next use of the copy triggers it is a design decision for LIB-37 (SR-09, review V-16).

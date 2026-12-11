# Class diagram of the core domain

Entities in `com.team35.library.domain` with their multiplicities, as stored by Flyway V1–V11. Getters, JPA constructors and ids are left out. Policies are built from `application.yml` (BR-20, SR-17).

```mermaid
classDiagram
    direction LR

    class Item {
        isbn : String
        title : String
        author : String
    }
    class Copy {
        barcode : String
        state : CopyState
        withdrawalReason : WithdrawalReason
        withdrawnAt : Instant
        lendTo(member, loanedAt, policy) Loan
        withdraw(reason, at)
    }
    class Member {
        username : String
        fullName : String
        category : MemberCategory
        role : Role
        active : boolean
        passwordHash : String
        deactivate()
    }
    class Loan {
        loanedAt : Instant
        dueAt : Instant
        status : LoanStatus
        returnedAt : Instant
        returnCopy(at)
    }
    class Reservation {
        reservedAt : Instant
        status : ReservationStatus
        holdUntil : Instant
        cancelReason : String
        setAside(copy, until)
        collect(at, policy) Loan
        expire() Copy
        cancel() Copy
        cancelBecauseTitleWithdrawn()
    }
    class Fine {
        amount : BigDecimal
        status : FineStatus
        createdAt : Instant
        clearedAt : Instant
        clear(librarian, at)
    }

    class CopyState {
        <<enumeration>>
        AVAILABLE
        LOANED
        RESERVED
        WITHDRAWN
    }
    class LoanStatus {
        <<enumeration>>
        ACTIVE
        RETURNED
    }
    class ReservationStatus {
        <<enumeration>>
        WAITING
        READY
        FULFILLED
        EXPIRED
        CANCELLED
    }
    class FineStatus {
        <<enumeration>>
        UNPAID
        CLEARED
    }
    class WithdrawalReason {
        <<enumeration>>
        LOST
        DAMAGED
        OUTDATED
        OTHER
    }
    class MemberCategory {
        <<enumeration>>
        UNDERGRADUATE
        GRADUATE
        ACADEMIC
        ADMINISTRATIVE
    }
    class Role {
        <<enumeration>>
        MEMBER
        LIBRARIAN
    }

    Item "1" -- "0..*" Copy : has
    Copy "1" -- "0..*" Loan : lent in
    Member "1" -- "0..*" Loan : borrows
    Item "1" -- "0..*" Reservation : reserved by
    Member "1" -- "0..*" Reservation : makes
    Reservation "0..*" --> "0..1" Copy : holds
    Loan "1" -- "0..1" Fine : fined by
    Member "1" -- "0..*" Fine : owes
    Fine "0..*" --> "0..1" Member : cleared by

    Copy ..> CopyState
    Loan ..> LoanStatus
    Reservation ..> ReservationStatus
    Fine ..> FineStatus
    Copy ..> WithdrawalReason
    Member ..> MemberCategory
    Member ..> Role

    note for Copy "BR-01: only an AVAILABLE copy is lent.\nAt most one ACTIVE loan per copy (UR-09, SR-15, ADR-001)."
    note for Member "BR-02: at most 3 / 4 / 5 / 3 ACTIVE loans by category (BorrowingLimitPolicy).\nBR-06: an inactive member cannot borrow or reserve.\nBR-13: at most 5 WAITING or READY reservations."
    note for Reservation "A READY, FULFILLED or EXPIRED reservation holds its copy and holdUntil;\na WAITING one holds none (V6, V8 checks). BR-09, BR-14, BR-15."
    note for Fine "One fine per loan (V7 unique loan_id), amount above 0. BR-11, SR-18.\nOnly a LIBRARIAN clears an UNPAID fine, once (LIB-63, UR-08);\na CLEARED fine has clearedAt and its librarian (V11 check)."
```

## Policies (configuration, BR-20, SR-17)

```mermaid
classDiagram
    direction LR
    class LoanPeriodPolicy {
        dueAt(category, loanedAt) Instant
    }
    class BorrowingLimitPolicy {
        <<interface>>
        limitFor(member) int
    }
    class LimitByCategory {
        limits : Map~MemberCategory, Integer~
    }
    class HoldWindowPolicy {
        holdUntil(setAsideAt) Instant
    }
    class FinePolicy {
        fineFor(category, dueAt, returnedAt) BigDecimal
    }
    class UnpaidFineBlockPolicy {
        blocks(unpaidFines) boolean
    }
    class ExamPeriod {
        from : LocalDate
        to : LocalDate
    }
    BorrowingLimitPolicy <|.. LimitByCategory
    HoldWindowPolicy "1" o-- "0..*" ExamPeriod

    note for LoanPeriodPolicy "BR-03 14 or 30 days; BR-04 closed days move the due date.\nDue at 23:59:59 Europe/Istanbul (OQ-07)."
    note for LimitByCategory "BR-02 after CR-06: UNDERGRADUATE 3, GRADUATE 4,\nACADEMIC 5, ADMINISTRATIVE 3 (OQ-02 ratified)."
    note for HoldWindowPolicy "BR-14: 72 h, 48 h in an exam period (OQ-06)."
    note for UnpaidFineBlockPolicy "BR-05: unpaid fines above the threshold block (0 TL, OQ-05)."
    note for FinePolicy "BR-11: (days late − grace) × rate, capped.\nLate days in calendar days (OQ-10, Q9 working assumption)."
```

Notes
- `Copy`, `Loan`, `Reservation` and `Fine` change state only through their own methods; the services (`LoanService`, `ReservationService`, `WithdrawalService`, `FineClearingService`) load and save them and read time from the injected `Clock`.
- `Item "1" -- "0..*" Copy` follows the schema: V1 does not stop an item from being stored before its first copy. The SRS glossary says an item has one or more copies (S1-Q06); the schema does not enforce that minimum.
- The multiplicity "0..*" on `Reservation → Copy` is over time: at any moment a copy is held by at most one READY reservation (BR-10).
- The category limits of LIB-48 are not in the code yet. The unpaid-fine block (BR-05) is checked by `LoanService` and `ReservationService` with `UnpaidFineBlockPolicy` (LIB-64) and lifted when the last unpaid fine is cleared (LIB-63).

# Class diagram of the core domain

Entities in `com.team35.library.domain` with their multiplicities, as stored by Flyway V1–V8. Getters, JPA constructors and ids are left out. Policies are built from `application.yml` (BR-20, SR-17).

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
        lendTo(member, loanedAt, policy) Loan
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
        setAside(copy, until)
        collect(at, policy) Loan
        expire() Copy
    }
    class Fine {
        amount : BigDecimal
        status : FineStatus
        createdAt : Instant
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
    }
    class FineStatus {
        <<enumeration>>
        UNPAID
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

    Copy ..> CopyState
    Loan ..> LoanStatus
    Reservation ..> ReservationStatus
    Fine ..> FineStatus
    Member ..> MemberCategory
    Member ..> Role

    note for Copy "BR-01: only an AVAILABLE copy is lent.\nAt most one ACTIVE loan per copy (UR-09, SR-15, ADR-001)."
    note for Member "BR-02: at most 3 ACTIVE loans (BorrowingLimitPolicy).\nBR-06: an inactive member cannot borrow or reserve.\nBR-13: at most 5 WAITING or READY reservations."
    note for Reservation "A READY, FULFILLED or EXPIRED reservation holds its copy and holdUntil;\na WAITING one holds none (V6, V8 checks). BR-09, BR-14, BR-15."
    note for Fine "One fine per loan (V7 unique loan_id), amount above 0.\nBR-11, SR-18. Clearing (PAID or CLEARED) planned in LIB-63."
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
    class SameLimitForEveryMember
    class HoldWindowPolicy {
        holdUntil(setAsideAt) Instant
    }
    class FinePolicy {
        fineFor(category, dueAt, returnedAt) BigDecimal
    }
    class ExamPeriod {
        from : LocalDate
        to : LocalDate
    }
    BorrowingLimitPolicy <|.. SameLimitForEveryMember
    HoldWindowPolicy "1" o-- "0..*" ExamPeriod

    note for LoanPeriodPolicy "BR-03 14 or 30 days; BR-04 closed days move the due date.\nDue at 23:59:59 Europe/Istanbul (OQ-07)."
    note for SameLimitForEveryMember "BR-02: 3 for every category until LIB-48 (OQ-02)."
    note for HoldWindowPolicy "BR-14: 72 h, 48 h in an exam period (OQ-06)."
    note for FinePolicy "BR-11: (days late − grace) × rate, capped.\nLate days in calendar days (OQ-10, Q9 working assumption)."
```

Notes
- `Copy`, `Loan` and `Reservation` change state only through their own methods; the services (`LoanService`, `ReservationService`) load and save them and read time from the injected `Clock`.
- `Item "1" -- "0..*" Copy` follows the schema: V1 does not stop an item from being stored before its first copy. The SRS glossary says an item has one or more copies (S1-Q06); the schema does not enforce that minimum.
- The multiplicity "0..*" on `Reservation → Copy` is over time: at any moment a copy is held by at most one READY reservation (BR-10).
- The member's unpaid-fine block (BR-05) and the category limits of LIB-48 are not in the code yet.

# Sequence diagram 2: a return with a fine and a waiting reservation

FS-02 "Record the return of a copy" (UR-02, BR-08, BR-11, BR-09, DT-01, SC-02). A librarian returns copy C2. The loan was overdue, and the title has WAITING reservations.

```mermaid
sequenceDiagram
    autonumber
    actor L as Librarian
    participant LS as LoanService
    participant LN as Loan
    participant FP as FinePolicy
    participant RS as ReservationService
    participant R as Reservation
    participant HW as HoldWindowPolicy
    participant DB as Database

    L->>LS: returnCopy("C2")
    activate LS
    LS->>DB: read copy C2
    alt C2 is not LOANED (AVAILABLE, RESERVED or WITHDRAWN)
        LS-->>L: refused: "This copy is not on loan and cannot be returned." (BR-08)
        Note over LS,DB: nothing changes
    else C2 is LOANED
        LS->>DB: find the ACTIVE loan of C2
        LS->>DB: SELECT … FOR UPDATE borrower's member row, then C2 (ADR-001)
        Note over LS,DB: a second desk returning C2 waits here,<br/>then reads C2 again: no longer LOANED → BR-08 refusal
        LS->>LN: returnCopy(now from Clock)
        Note over LN: loan RETURNED with returnedAt,<br/>copy C2 → AVAILABLE
        LS->>FP: fineFor(category, dueAt, now)
        FP-->>LS: amount (BR-11: days late − grace × rate, capped)
        opt amount > 0
            LS->>DB: INSERT fine (UNPAID) for this loan and member (SR-18)
        end
        LS->>RS: allocate(C2)
        activate RS
        RS->>DB: WAITING reservations of the title, oldest first
        loop each waiter in queue order (DT-01)
            Note over RS: skip if inactive (BR-06), overdue or with unpaid fines (BR-05),<br/>at the limit (BR-02) or has the title on loan (R5)
        end
        alt an eligible waiter is found
            RS->>HW: holdUntil(now)
            HW-->>RS: now + 72 h (48 h in an exam period, BR-14)
            RS->>R: setAside(C2, holdUntil)
            Note over R: reservation READY,<br/>copy C2 → RESERVED (hold shelf)
        else no eligible waiter
            Note over RS: copy C2 stays AVAILABLE (open shelf)
        end
        deactivate RS
        LS-->>L: returned, fine amount if any,<br/>hold shelf or open shelf
    end
    deactivate LS
```

Notes
- Everything after the check runs in one transaction; if any step fails, nothing is saved.
- Skipped waiters keep their place in the queue (BR-09). Two copies returned at the same moment go to two different waiters (BR-10, `ReturnAllocationIT`).
- The eligibility check also skips a waiter with unpaid fines above the threshold (BR-05, LIB-64).
- Two desks returning the same copy at once: the return locks the borrower, then the copy, in the same order as a lend (ADR-001, LIB-66), so the copy is returned once, gets at most one fine and goes to at most one waiter; a return and a lend cannot deadlock.
- Tests: `OverdueFineIT`, `FinePolicyTest`, `ReturnAllocationIT`, `LoanServiceIT`, `ConcurrentReturnIT`.

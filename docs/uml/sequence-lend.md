# Sequence diagram 1: two desks lend at the same moment

FS-01 "Lend a copy" with the competing desk of SC-01 (UR-09, SR-15, S1-Q26, S1-Q27). Locking as decided in [ADR-001](../adr/ADR-001-pessimistic-locking-for-lending.md). Desk 1 lends copy C1 to member M1; desk 2 tries to lend the same copy to M2 while desk 1's transaction is still open. The desk page for this flow is `/librarian/desk` (LIB-39).

```mermaid
sequenceDiagram
    autonumber
    actor D1 as Librarian at desk 1
    actor D2 as Librarian at desk 2
    participant LS as LoanService
    participant DB as Database

    D1->>LS: lend("C1", "M1")
    activate LS
    LS->>DB: read copy C1 and member M1
    DB-->>LS: C1 AVAILABLE
    LS->>DB: SELECT member M1 FOR UPDATE
    LS->>DB: SELECT copy C1 FOR UPDATE
    DB-->>LS: C1 AVAILABLE (locked)
    Note over LS: checks: not overdue (BR-05),<br/>below the limit (BR-02), active (BR-06)
    LS->>DB: INSERT loan (ACTIVE, due date BR-03, BR-04)<br/>UPDATE C1 → LOANED

    D2->>LS: lend("C1", "M2")
    activate LS
    LS->>DB: read copy C1 and member M2
    DB-->>LS: C1 AVAILABLE (desk 1 not committed yet)
    LS->>DB: SELECT member M2 FOR UPDATE
    LS->>DB: SELECT copy C1 FOR UPDATE
    Note over DB: desk 2 waits: desk 1 holds the lock on C1

    LS->>DB: COMMIT (desk 1)
    LS-->>D1: loan created, due date shown
    deactivate LS

    DB-->>LS: C1 LOANED (locked, read again)
    Note over LS: AVAILABLE before the lock, LOANED after it
    LS->>DB: ROLLBACK (desk 2)
    LS-->>D2: refused: "Copy was just lent by another desk." (S1-Q26)
    deactivate LS
```

Notes
- Nothing changes for the refused desk: no loan, no change to the copy or the member (FS-01 error outcomes).
- If desk 1 had committed before desk 2's lend started (between desk 2's preview and confirmation), desk 2 would read C1 as LOANED at once and get "This copy is on loan, due back on <date>." (BR-01) instead (ADR-001).
- The same locks protect the borrowing limit (S1-Q27): if desk 2 lent a different copy to M1 instead, it would wait on the lock of M1, then count desk 1's loan and be refused with "M1 already has 3 items on loan (limit 3)." when M1 had one free slot.
- Locks are always taken member first, then copy, so two lends cannot deadlock (ADR-001).
- Tests: `ConcurrentLoanIT` (both cases, repeated), `LoanServiceIT` (single-desk refusals).

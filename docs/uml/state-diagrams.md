# State diagrams

## Copy (`CopyState`)

States of one physical copy (course topic 15: Available, Loaned, Reserved, Withdrawn). Transitions name the rule and the method that makes them.

```mermaid
stateDiagram-v2
    [*] --> AVAILABLE : copy catalogued

    AVAILABLE --> LOANED : lend [member eligible]<br/>Copy.lendTo — BR-01, BR-02, BR-05, BR-06
    LOANED --> AVAILABLE : return [no eligible waiter]<br/>Loan.returnCopy — BR-08, BR-09
    LOANED --> RESERVED : return [eligible waiter]<br/>Reservation.setAside — BR-09, BR-14
    RESERVED --> LOANED : holder collects<br/>Reservation.collect — BR-01, DT-01
    RESERVED --> RESERVED : hold expires [next eligible waiter]<br/>Reservation.expire, then setAside — BR-15, BR-14
    RESERVED --> AVAILABLE : hold expires [no eligible waiter]<br/>Reservation.expire — BR-15
    RESERVED --> RESERVED : hold cancelled [next eligible waiter]<br/>Reservation.cancel, then setAside — BR-16
    RESERVED --> AVAILABLE : hold cancelled [no eligible waiter]<br/>Reservation.cancel — BR-16
    AVAILABLE --> WITHDRAWN : withdraw with a reason<br/>Copy.withdraw — BR-17

    WITHDRAWN --> [*]
```

Notes
- Refused events leave the state unchanged:
  - lending a LOANED copy, or a RESERVED copy for another member (BR-01);
  - returning a copy that is not LOANED (BR-08);
  - withdrawing a LOANED or RESERVED copy (BR-17, BR-18).
- On return the copy passes through AVAILABLE and is then set aside in the same transaction, so no other desk ever sees it AVAILABLE in between.
- WITHDRAWN is final: no rule brings a withdrawn copy back.
- Tests: `CopyTest`, `CopyLendingTest`, `CopyReturnTest`, `ReservationHoldTest`, `ReturnAllocationIT`, `HoldExpiryIT`.

## Reservation (`ReservationStatus`)

```mermaid
stateDiagram-v2
    [*] --> WAITING : reserve [no copy AVAILABLE, not all WITHDRAWN,<br/>no loan or open reservation of the title, fewer than 5 open]<br/>BR-12, BR-13

    WAITING --> READY : a returned copy is set aside for it<br/>Reservation.setAside — BR-09, BR-14
    READY --> FULFILLED : holder borrows the held copy<br/>Reservation.collect — DT-01
    FULFILLED --> [*]

    WAITING --> CANCELLED : cancelled by member or librarian<br/>Reservation.cancel — BR-16
    READY --> EXPIRED : hold deadline passed, not collected<br/>Reservation.expire (scheduled check) — BR-15
    EXPIRED --> [*]
    READY --> CANCELLED : cancelled, copy released<br/>Reservation.cancel — BR-16
    WAITING --> CANCELLED : last copy of the title withdrawn ("title withdrawn")<br/>Reservation.cancelBecauseTitleWithdrawn — BR-18
    CANCELLED --> [*]
```

Notes
- An expired reservation is kept as EXPIRED with its copy and deadline, and has left the queue; the member must reserve again (BR-15, LIB-37). Expiry runs as a scheduled check, so a hold can outlive its deadline by at most one interval (SR-09). A cancelled reservation is kept as CANCELLED and has left the queue (LIB-36); a READY one releases its copy as on expiry.
- A READY hold is still valid exactly at its deadline (BR-14).
- Tests: `ReservationServiceIT`, `ReservationHoldTest`, `HoldWindowPolicyTest`, `ReturnAllocationIT`, `HoldExpiryIT`, `HoldExpiryJobIT`.

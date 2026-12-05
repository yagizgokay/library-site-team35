package com.team35.library.domain;

/**
 * States of a reservation: open while waiting in the queue or ready on the hold shelf (S1-Q15);
 * fulfilled once the member has borrowed the copy held for them (LIB-34).
 */
public enum ReservationStatus {
    WAITING,
    READY,
    FULFILLED
}

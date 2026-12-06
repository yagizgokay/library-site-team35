package com.team35.library.domain;

/**
 * States of a reservation: open while waiting in the queue or ready on the hold shelf (S1-Q15);
 * fulfilled once the member has borrowed the copy held for them (LIB-34); expired when the hold deadline passed
 * without the copy being collected (LIB-37, BR-15). An expired reservation has left the queue.
 */
public enum ReservationStatus {
    WAITING,
    READY,
    FULFILLED,
    EXPIRED
}

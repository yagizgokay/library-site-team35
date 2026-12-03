package com.team35.library.domain;

/** States of an open reservation: waiting in the queue, or ready on the hold shelf (S1-Q15). */
public enum ReservationStatus {
    WAITING,
    READY
}

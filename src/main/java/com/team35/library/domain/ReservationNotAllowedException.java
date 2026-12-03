package com.team35.library.domain;

/** Thrown when a title may not be reserved (S1-Q14, S1-Q15); nothing is changed. */
public class ReservationNotAllowedException extends RuntimeException {

    public ReservationNotAllowedException(String message) {
        super(message);
    }
}

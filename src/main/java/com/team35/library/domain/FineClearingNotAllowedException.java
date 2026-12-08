package com.team35.library.domain;

/** Thrown when a fine may not be cleared (UR-07, UR-08, SR-18); nothing is changed. */
public class FineClearingNotAllowedException extends RuntimeException {

    public FineClearingNotAllowedException(String message) {
        super(message);
    }
}

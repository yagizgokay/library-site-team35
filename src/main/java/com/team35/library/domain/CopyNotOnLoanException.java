package com.team35.library.domain;

/** Thrown when a return is recorded for a copy that is not on loan (BR-08); nothing is changed. */
public class CopyNotOnLoanException extends RuntimeException {

    private final CopyState state;

    public CopyNotOnLoanException(CopyState state) {
        super("This copy is not on loan and cannot be returned.");
        this.state = state;
    }

    public CopyState getState() {
        return state;
    }
}

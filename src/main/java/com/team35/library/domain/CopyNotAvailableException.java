package com.team35.library.domain;

/** Thrown when a copy that is not AVAILABLE is asked to be lent; nothing is changed. */
public class CopyNotAvailableException extends RuntimeException {

    private final CopyState state;

    public CopyNotAvailableException(String barcode, CopyState state) {
        super("Copy " + barcode + " is " + state + " and cannot be lent");
        this.state = state;
    }

    public CopyState getState() {
        return state;
    }
}

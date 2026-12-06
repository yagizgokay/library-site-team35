package com.team35.library.service;

/** Refusal when the desk enters a barcode or username that does not exist (FS-01, FS-02 team assumption). */
public class UnknownRecordException extends RuntimeException {

    public UnknownRecordException(String message) {
        super(message);
    }
}

package com.team35.library.domain;

/** Thrown when a copy may not be withdrawn (BR-17); nothing is changed. */
public class WithdrawalNotAllowedException extends RuntimeException {

    public WithdrawalNotAllowedException(String message) {
        super(message);
    }
}

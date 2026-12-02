package com.team35.library.domain;

import java.time.Instant;

/** A loan of one copy to one member. */
public class Loan {

    Loan(Copy copy, Member member, Instant loanedAt, Instant dueAt) {
        // stub: behaviour added test-first (LIB-29)
    }

    public Copy getCopy() {
        return null;
    }

    public Member getMember() {
        return null;
    }

    public Instant getLoanedAt() {
        return null;
    }

    public Instant getDueAt() {
        return null;
    }

    public LoanStatus getStatus() {
        return null;
    }
}

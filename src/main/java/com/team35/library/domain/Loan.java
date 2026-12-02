package com.team35.library.domain;

import java.time.Instant;

/** A loan of one copy to one member. */
public class Loan {

    private final Copy copy;
    private final Member member;
    private final Instant loanedAt;
    private final Instant dueAt;
    private final LoanStatus status;

    Loan(Copy copy, Member member, Instant loanedAt, Instant dueAt) {
        this.copy = copy;
        this.member = member;
        this.loanedAt = loanedAt;
        this.dueAt = dueAt;
        this.status = LoanStatus.ACTIVE;
    }

    public Copy getCopy() {
        return copy;
    }

    public Member getMember() {
        return member;
    }

    public Instant getLoanedAt() {
        return loanedAt;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public LoanStatus getStatus() {
        return status;
    }
}

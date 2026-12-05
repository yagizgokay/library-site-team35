package com.team35.library.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/** A loan of one copy to one member. */
@Entity
@Table(name = "loans")
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "copy_id", nullable = false)
    private Copy copy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "loaned_at", nullable = false)
    private Instant loanedAt;

    @Column(name = "due_at", nullable = false)
    private Instant dueAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LoanStatus status;

    @Column(name = "returned_at")
    private Instant returnedAt;

    protected Loan() {
        // for JPA
    }

    Loan(Copy copy, Member member, Instant loanedAt, Instant dueAt) {
        this.copy = copy;
        this.member = member;
        this.loanedAt = loanedAt;
        this.dueAt = dueAt;
        this.status = LoanStatus.ACTIVE;
    }

    public Long getId() {
        return id;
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

    public Instant getReturnedAt() {
        return returnedAt;
    }

    /** Records the return of the copy at the given moment (BR-08). */
    public void returnCopy(Instant at) {
        if (status != LoanStatus.ACTIVE) {
            throw new CopyNotOnLoanException(copy.getState());
        }
        this.status = LoanStatus.RETURNED;
        this.returnedAt = at;
        copy.markReturned();
    }
}

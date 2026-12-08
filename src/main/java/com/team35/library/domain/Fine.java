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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/** A simulated fine for one overdue loan, recorded when the copy is returned (S1-Q11, BR-11). */
@Entity
@Table(name = "fines")
public class Fine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loan_id", nullable = false, unique = true)
    private Loan loan;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private FineStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "cleared_at")
    private Instant clearedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cleared_by_id")
    private Member clearedBy;

    protected Fine() {
        // for JPA
    }

    /** An UNPAID fine of the given amount for the loan's member. */
    public Fine(Loan loan, BigDecimal amount, Instant createdAt) {
        this.loan = loan;
        this.member = loan.getMember();
        this.amount = amount;
        this.status = FineStatus.UNPAID;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Loan getLoan() {
        return loan;
    }

    public Member getMember() {
        return member;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public FineStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** When a librarian cleared the fine, or {@code null} while it is unpaid. */
    public Instant getClearedAt() {
        return clearedAt;
    }

    /** The librarian who cleared the fine, or {@code null} while it is unpaid. */
    public Member getClearedBy() {
        return clearedBy;
    }

    /**
     * Records that the fine was paid at the desk and cleared by this librarian (LIB-63, UR-07, SR-18). Only a
     * librarian may clear a fine (UR-08), and only once; a refusal changes nothing.
     */
    public void clear(Member librarian, Instant at) {
        if (librarian.getRole() != Role.LIBRARIAN) {
            throw new FineClearingNotAllowedException("Only a librarian can clear a fine.");
        }
        if (status == FineStatus.CLEARED) {
            throw new FineClearingNotAllowedException("This fine is already cleared.");
        }
        this.status = FineStatus.CLEARED;
        this.clearedAt = at;
        this.clearedBy = librarian;
    }
}

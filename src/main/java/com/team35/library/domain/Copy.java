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

/** A physical copy of an item, identified by its barcode. */
@Entity
@Table(name = "copies")
public class Copy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private Item item;

    @Column(nullable = false, unique = true, length = 32)
    private String barcode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CopyState state;

    protected Copy() {
        // for JPA
    }

    public Copy(Item item, String barcode) {
        this.item = item;
        this.barcode = barcode;
        this.state = CopyState.AVAILABLE;
    }

    public Long getId() {
        return id;
    }

    public Item getItem() {
        return item;
    }

    public String getBarcode() {
        return barcode;
    }

    public CopyState getState() {
        return state;
    }

    /** Lends this copy to the member; the due date comes from the loan period policy. */
    public Loan lendTo(Member member, Instant loanedAt, LoanPeriodPolicy policy) {
        if (state != CopyState.AVAILABLE) {
            throw new CopyNotAvailableException(barcode, state);
        }
        if (!member.isActive()) {
            throw new MemberNotEligibleException(member.getUsername(), "the account is inactive");
        }
        this.state = CopyState.LOANED;
        return new Loan(this, member, loanedAt, policy.dueAt(member.getCategory(), loanedAt));
    }

    /** The copy is back on the shelf after its loan was returned. */
    void markReturned() {
        this.state = CopyState.AVAILABLE;
    }

    /** The copy is on the hold shelf for a reservation (BR-09). */
    void markReserved() {
        this.state = CopyState.RESERVED;
    }

    /** The copy leaves the hold shelf, for example when its reservation is collected. */
    void releaseHold() {
        this.state = CopyState.AVAILABLE;
    }
}

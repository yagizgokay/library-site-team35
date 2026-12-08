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

    @Enumerated(EnumType.STRING)
    @Column(name = "withdrawal_reason", length = 16)
    private WithdrawalReason withdrawalReason;

    @Column(name = "withdrawn_at")
    private Instant withdrawnAt;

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

    /** Why the copy was withdrawn, or {@code null} while it is in circulation (BR-17). */
    public WithdrawalReason getWithdrawalReason() {
        return withdrawalReason;
    }

    /** When the copy was withdrawn, or {@code null} while it is in circulation. */
    public Instant getWithdrawnAt() {
        return withdrawnAt;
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

    /**
     * A librarian withdraws this copy, giving a reason (LIB-40, BR-17, SR-16): it is no longer lent or counted.
     * Only an AVAILABLE copy can be withdrawn; anything else is refused and nothing changes.
     */
    public void withdraw(WithdrawalReason reason, Instant at) {
        if (state == CopyState.LOANED) {
            throw new WithdrawalNotAllowedException("This copy is on loan and cannot be withdrawn. Record its return first.");
        }
        if (state == CopyState.RESERVED) {
            throw new WithdrawalNotAllowedException(
                    "This copy is held for a reservation and cannot be withdrawn. Cancel the reservation first.");
        }
        if (state == CopyState.WITHDRAWN) {
            throw new WithdrawalNotAllowedException("This copy is already withdrawn.");
        }
        if (reason == null) {
            throw new WithdrawalNotAllowedException("Choose a reason: lost, damaged, outdated or other.");
        }
        this.state = CopyState.WITHDRAWN;
        this.withdrawalReason = reason;
        this.withdrawnAt = at;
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

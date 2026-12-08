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

/** A member's reservation of a title when no copy is on the shelf (S1-Q14). */
@Entity
@Table(name = "reservations")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private Item item;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "reserved_at", nullable = false)
    private Instant reservedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ReservationStatus status;

    /** The copy set aside on the hold shelf for this reservation, once it is READY. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "copy_id")
    private Copy copy;

    @Column(name = "hold_until")
    private Instant holdUntil;

    /** Set when the system cancels the reservation, e.g. "title withdrawn" (BR-18). */
    @Column(name = "cancel_reason", length = 64)
    private String cancelReason;

    protected Reservation() {
        // for JPA
    }

    public Reservation(Item item, Member member, Instant reservedAt) {
        this.item = item;
        this.member = member;
        this.reservedAt = reservedAt;
        this.status = ReservationStatus.WAITING;
    }

    public Long getId() {
        return id;
    }

    public Item getItem() {
        return item;
    }

    public Member getMember() {
        return member;
    }

    public Instant getReservedAt() {
        return reservedAt;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public Copy getCopy() {
        return copy;
    }

    public Instant getHoldUntil() {
        return holdUntil;
    }

    /** Why the reservation was cancelled by the system, e.g. "title withdrawn" (BR-18); {@code null} otherwise. */
    public String getCancelReason() {
        return cancelReason;
    }

    /** Sets the returned copy aside for this reservation until the given deadline (BR-09, BR-14). */
    public void setAside(Copy returned, Instant until) {
        this.status = ReservationStatus.READY;
        this.copy = returned;
        this.holdUntil = until;
        returned.markReserved();
    }

    /**
     * The hold deadline passed without the copy being collected (LIB-37, BR-15): the reservation leaves the queue as
     * EXPIRED and its copy comes off the hold shelf. Returns the copy, to be passed on to the next waiter.
     */
    public Copy expire() {
        if (status != ReservationStatus.READY) {
            throw new IllegalStateException("Only a READY reservation can expire");
        }
        this.status = ReservationStatus.EXPIRED;
        copy.releaseHold();
        return copy;
    }

    /**
     * The member or a librarian cancels this open reservation (LIB-36, BR-16): it leaves the queue as CANCELLED.
     * A READY reservation's copy comes off the hold shelf and is returned, to be passed on to the next waiter as on
     * expiry (BR-15); a WAITING reservation has no copy and returns {@code null}. A reservation that is no longer
     * open is refused and nothing changes.
     */
    public Copy cancel() {
        if (status != ReservationStatus.WAITING && status != ReservationStatus.READY) {
            throw new ReservationNotAllowedException("This reservation is no longer open, so it cannot be cancelled.");
        }
        boolean wasReady = status == ReservationStatus.READY;
        this.status = ReservationStatus.CANCELLED;
        if (!wasReady) {
            return null;
        }
        copy.releaseHold();
        return copy;
    }

    /**
     * The title's last copy in circulation was withdrawn (LIB-40, BR-18): this waiting reservation can never be
     * served, so it is cancelled with the reason "title withdrawn".
     */
    public void cancelBecauseTitleWithdrawn() {
        if (status != ReservationStatus.WAITING) {
            throw new IllegalStateException("Only a WAITING reservation is cancelled when its title is withdrawn");
        }
        this.status = ReservationStatus.CANCELLED;
        this.cancelReason = "title withdrawn";
    }

    /** The member collects the copy held for them: the reservation is fulfilled and the copy is lent (LIB-34). */
    public Loan collect(Instant at, LoanPeriodPolicy policy) {
        if (status != ReservationStatus.READY) {
            throw new IllegalStateException("Only a READY reservation can be collected");
        }
        this.status = ReservationStatus.FULFILLED;
        copy.releaseHold();
        return copy.lendTo(member, at, policy);
    }
}

package com.team35.library.service;

import com.team35.library.domain.BorrowingLimitPolicy;
import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.FineStatus;
import com.team35.library.domain.HoldWindowPolicy;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberNotEligibleException;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationNotAllowedException;
import com.team35.library.domain.ReservationStatus;
import com.team35.library.domain.UnpaidFineBlockPolicy;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.FineRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import com.team35.library.repo.ReservationRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reserves titles when no copy is on the shelf (LIB-35) and offers returned copies to the queue (LIB-34). Time is read only from the injected Clock. */
@Service
public class ReservationService {

    /** Reservations that are still open: waiting in the queue or ready on the hold shelf (S1-Q15). */
    private static final Set<ReservationStatus> OPEN = EnumSet.of(ReservationStatus.WAITING, ReservationStatus.READY);

    /** Fixed ceiling of open reservations per member, whatever the category (S1-Q15, BR-13). */
    static final int MAX_OPEN_RESERVATIONS = 5;

    private final ItemRepository items;
    private final CopyRepository copies;
    private final MemberRepository members;
    private final LoanRepository loans;
    private final ReservationRepository reservations;
    private final HoldWindowPolicy holdWindow;
    private final BorrowingLimitPolicy limits;
    private final FineRepository fines;
    private final UnpaidFineBlockPolicy fineBlock;
    private final Clock clock;

    @PersistenceContext
    private EntityManager entityManager;

    public ReservationService(ItemRepository items, CopyRepository copies, MemberRepository members,
            LoanRepository loans, ReservationRepository reservations, HoldWindowPolicy holdWindow,
            BorrowingLimitPolicy limits, FineRepository fines, UnpaidFineBlockPolicy fineBlock, Clock clock) {
        this.items = items;
        this.copies = copies;
        this.members = members;
        this.loans = loans;
        this.reservations = reservations;
        this.holdWindow = holdWindow;
        this.limits = limits;
        this.fines = fines;
        this.fineBlock = fineBlock;
        this.clock = clock;
    }

    /**
     * Expires every hold whose deadline has passed (LIB-37, BR-15, SR-09): the reservation becomes EXPIRED and the
     * copy goes to the next eligible waiter or back to the shelf. Returns how many holds expired.
     */
    @Transactional
    public int expireHolds() {
        int expired = 0;
        Instant now = clock.instant();
        for (Reservation hold : reservations.findByStatusAndHoldUntilBefore(ReservationStatus.READY, now)) {
            // Lock the copy row as a desk lend does (ADR-001), then read the hold again: if the holder collected it
            // in the meantime, the committed loan wins and the hold is left alone. No member row is locked here, so
            // this cannot deadlock with a lend (member, then copy).
            entityManager.refresh(hold.getCopy(), LockModeType.PESSIMISTIC_WRITE);
            entityManager.refresh(hold);
            if (hold.getStatus() != ReservationStatus.READY || !hold.getHoldUntil().isBefore(now)) {
                continue;
            }
            allocate(hold.expire());
            expired++;
        }
        return expired;
    }

    /** Reserves the title with this ISBN for the member with this username. */
    @Transactional
    public Reservation reserve(String isbn, String username) {
        // LIB-71: the catalogue page posts the ISBN, so an unknown one is refused in plain words (team wording).
        Item item = items.findByIsbn(isbn).orElseThrow(() -> new UnknownRecordException("No title with ISBN " + isbn + "."));
        Member member = members.findByUsername(username).orElseThrow();
        // LIB-66 (ADR-001): lock the member row and read it again before the checks, so a second reservation for the
        // same member waits for the first one's commit and then counts it (BR-12 duplicate title, BR-13 limit of 5).
        // Member first, as in lending and returning.
        entityManager.refresh(member, LockModeType.PESSIMISTIC_WRITE);
        // LIB-66 (ADR-001): then lock the title's item row, so a withdrawal of its last copy at the same moment either
        // commits first, and this reservation is refused because the title is withdrawn, or waits and then cancels it
        // (BR-18). Member, then item, as in the lock order member, item, copy.
        entityManager.refresh(item, LockModeType.PESSIMISTIC_WRITE);
        if (!member.isActive()) {
            throw new MemberNotEligibleException("Member " + member.getUsername() + " cannot reserve: the account is inactive");
        }
        Instant now = clock.instant();
        if (loans.existsByMemberAndStatusAndDueAtBefore(member, LoanStatus.ACTIVE, now)) {
            throw new MemberNotEligibleException("Member " + member.getUsername() + " cannot reserve: has an overdue loan");
        }
        if (hasBlockingFines(member)) {
            // BR-05; the wording is the team's working assumption until the client answers OQ-12 (LIB-56).
            throw new MemberNotEligibleException("Member " + member.getUsername() + " cannot reserve: has unpaid fines");
        }
        if (copies.existsByItemAndState(item, CopyState.AVAILABLE)) {
            throw new ReservationNotAllowedException("A copy of this title is on the shelf; borrow it at the desk.");
        }
        if (!copies.existsByItemAndStateNot(item, CopyState.WITHDRAWN)) {
            throw new ReservationNotAllowedException("All copies of this title are withdrawn; it cannot be reserved.");
        }
        if (loans.existsByMemberAndCopyItemAndStatus(member, item, LoanStatus.ACTIVE)) {
            throw new ReservationNotAllowedException("You already have this title on loan.");
        }
        if (reservations.existsByMemberAndItemAndStatusIn(member, item, OPEN)) {
            throw new ReservationNotAllowedException("You have already reserved this title.");
        }
        long open = reservations.countByMemberAndStatusIn(member, OPEN);
        if (open >= MAX_OPEN_RESERVATIONS) {
            throw new ReservationNotAllowedException(
                    "You already have " + open + " open reservations (limit " + MAX_OPEN_RESERVATIONS + ").");
        }
        return reservations.save(new Reservation(item, member, now));
    }

    /**
     * Offers a copy that has just come back to the title's queue (LIB-34, BR-09): the first waiting
     * reservation whose member could borrow it, and does not already have the title on loan (S1-Q14),
     * gets it on the hold shelf. Skipped reservations stay
     * WAITING with their original reservation time, so they keep their place. Runs inside the caller's
     * transaction.
     *
     * <p>The chosen reservation is locked and read again before the copy is set aside (PR #42 review): if the member
     * is cancelling it at this moment, the cancel commits first, the reservation is no longer WAITING, and the copy
     * goes to the next eligible waiter or back to the shelf instead of to a cancelled reservation.
     */
    @Transactional
    public void allocate(Copy returned) {
        reservations.findByItemAndStatusOrderByReservedAtAscIdAsc(returned.getItem(), ReservationStatus.WAITING)
                .stream()
                .filter(waiting -> canBorrowNow(waiting.getMember())
                        && !loans.existsByMemberAndCopyItemAndStatus(waiting.getMember(), returned.getItem(), LoanStatus.ACTIVE))
                .filter(this::stillWaitingAfterLock)
                .findFirst()
                .ifPresent(first -> first.setAside(returned, holdWindow.holdUntil(clock.instant())));
    }

    /** Locks the reservation row, reads it again and tells whether it is still WAITING. */
    private boolean stillWaitingAfterLock(Reservation waiting) {
        entityManager.refresh(waiting, LockModeType.PESSIMISTIC_WRITE);
        return waiting.getStatus() == ReservationStatus.WAITING;
    }

    /** True if the member could borrow one more copy now: active, not blocked, below the limit (S1-Q17). */
    private boolean canBorrowNow(Member member) {
        return member.isActive()
                && !loans.existsByMemberAndStatusAndDueAtBefore(member, LoanStatus.ACTIVE, clock.instant())
                && !hasBlockingFines(member)
                && loans.countByMemberAndStatus(member, LoanStatus.ACTIVE) < limits.limitFor(member);
    }

    /** True if the member's unpaid fines are above the blocking threshold (BR-05, SR-04). */
    private boolean hasBlockingFines(Member member) {
        return fineBlock.blocks(fines.totalAmount(member, FineStatus.UNPAID));
    }

    /**
     * The member cancels one of their own open reservations (LIB-36, BR-16, SR-11). A reservation of another member is
     * refused as if it did not exist, and nothing changes.
     */
    @Transactional
    public CancelledReservation cancelOwn(Long reservationId, String username) {
        Reservation reservation = reservations.findWithItemAndMemberById(reservationId)
                .filter(found -> found.getMember().getUsername().equals(username))
                .orElseThrow(() -> unknownReservation(reservationId));
        return cancel(reservation);
    }

    /** A librarian cancels any open reservation (LIB-36, BR-16, SR-11). */
    @Transactional
    public CancelledReservation cancelAny(Long reservationId) {
        Reservation reservation = reservations.findWithItemAndMemberById(reservationId)
                .orElseThrow(() -> unknownReservation(reservationId));
        return cancel(reservation);
    }

    /**
     * Cancels the reservation and, if it was READY, offers its copy to the next eligible waiter or puts it back on the
     * shelf (BR-16 via BR-15). A READY hold is handled as in {@link #expireHolds()}: the copy row is locked first and
     * the reservation read again, so a desk collecting the same hold at the same moment either wins or is refused.
     *
     * <p>A WAITING reservation is locked and read again first (PR #42 review): a desk return that is giving it a copy
     * at this moment commits first, and the cancel then sees it READY and releases the copy, instead of overwriting the
     * hold and leaving the copy RESERVED for nobody. Only in that case is the copy locked after the reservation; the
     * only other transaction that could hold that copy then is a desk collecting this same new hold, and if the two
     * deadlock the database aborts one of them.
     */
    private CancelledReservation cancel(Reservation reservation) {
        if (reservation.getStatus() == ReservationStatus.WAITING) {
            entityManager.refresh(reservation, LockModeType.PESSIMISTIC_WRITE);
        }
        if (reservation.getStatus() == ReservationStatus.READY) {
            entityManager.refresh(reservation.getCopy(), LockModeType.PESSIMISTIC_WRITE);
            entityManager.refresh(reservation);
        }
        String title = reservation.getItem().getTitle();
        String memberName = reservation.getMember().getFullName();
        Copy released = reservation.cancel();
        if (released == null) {
            return new CancelledReservation(title, memberName, null, null, null);
        }
        allocate(released);
        return reservations.findByCopyAndStatus(released, ReservationStatus.READY)
                .map(next -> new CancelledReservation(title, memberName, released.getBarcode(),
                        next.getMember().getFullName(),
                        LocalDateTime.ofInstant(next.getHoldUntil(), clock.getZone()).truncatedTo(ChronoUnit.MINUTES)))
                .orElse(new CancelledReservation(title, memberName, released.getBarcode(), null, null));
    }

    private static UnknownRecordException unknownReservation(Long reservationId) {
        return new UnknownRecordException("No reservation " + reservationId + ".");
    }

    /** The reservation's place in its title's queue, counted from 1; the member never sees who is ahead (S1-Q05). */
    @Transactional(readOnly = true)
    public int queuePosition(Long reservationId) {
        Reservation reservation = reservations.findWithItemAndMemberById(reservationId).orElseThrow();
        long ahead = reservations.countByItemAndStatusAndReservedAtBefore(
                reservation.getItem(), ReservationStatus.WAITING, reservation.getReservedAt());
        return (int) ahead + 1;
    }
}

package com.team35.library.service;

import com.team35.library.domain.BorrowingLimitPolicy;
import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyNotAvailableException;
import com.team35.library.domain.CopyNotOnLoanException;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Fine;
import com.team35.library.domain.FinePolicy;
import com.team35.library.domain.FineStatus;
import com.team35.library.domain.Loan;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberNotEligibleException;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationStatus;
import com.team35.library.domain.UnpaidFineBlockPolicy;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.FineRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import com.team35.library.repo.ReservationRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lends and takes back copies at the circulation desk (LIB-29, LIB-33) and fines late returns (LIB-61). Time is read only from the injected Clock. */
@Service
public class LoanService {

    private final CopyRepository copies;
    private final MemberRepository members;
    private final LoanRepository loans;
    private final LoanPeriodPolicy policy;
    private final BorrowingLimitPolicy limits;
    private final ReservationService reservations;
    private final ReservationRepository holds;
    private final FinePolicy finePolicy;
    private final FineRepository fines;
    private final UnpaidFineBlockPolicy fineBlock;
    private final Clock clock;

    @PersistenceContext
    private EntityManager entityManager;

    public LoanService(CopyRepository copies, MemberRepository members, LoanRepository loans,
            LoanPeriodPolicy policy, BorrowingLimitPolicy limits, ReservationService reservations,
            ReservationRepository holds, FinePolicy finePolicy, FineRepository fines, UnpaidFineBlockPolicy fineBlock,
            Clock clock) {
        this.copies = copies;
        this.members = members;
        this.loans = loans;
        this.policy = policy;
        this.limits = limits;
        this.reservations = reservations;
        this.holds = holds;
        this.finePolicy = finePolicy;
        this.fines = fines;
        this.fineBlock = fineBlock;
        this.clock = clock;
    }

    /** Lends the copy with this barcode to the member with this username. */
    @Transactional
    public Loan lend(String barcode, String username) {
        Copy copy = copyWithBarcode(barcode);
        Member member = memberWithUsername(username);
        // LIB-31 (ADR-001): lock the member row, then the copy row, and read them again, so a second desk lending
        // the same copy or to the same member waits for the first one's commit. Always member first: no deadlock.
        CopyState seenBeforeLock = copy.getState();
        entityManager.refresh(member, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(copy, LockModeType.PESSIMISTIC_WRITE);
        if (seenBeforeLock == CopyState.AVAILABLE && copy.getState() == CopyState.LOANED) {
            throw new CopyNotAvailableException(CopyState.LOANED, "Copy was just lent by another desk.");
        }
        Instant now = clock.instant();
        Optional<Reservation> hold = checkCanLend(copy, member, now);
        Loan loan = hold.isPresent() ? hold.get().collect(now, policy) : copy.lendTo(member, now, policy);
        return loans.save(loan);
    }

    /** Records the return of the copy with this barcode (LIB-33, BR-08) and an UNPAID fine if it was late (LIB-61, BR-11). */
    @Transactional
    public Loan returnCopy(String barcode) {
        Copy copy = copyWithBarcode(barcode);
        if (copy.getState() != CopyState.LOANED) {
            throw new CopyNotOnLoanException(copy.getState());
        }
        Loan loan = loans.findByCopyAndStatus(copy, LoanStatus.ACTIVE).orElseThrow();
        // LIB-66 (ADR-001): lock the borrower's member row, then the copy row, in the same order as lend, and read
        // them again. A second desk returning the same copy waits for the first one's commit, then sees the copy is
        // no longer LOANED and gets the BR-08 refusal; a return and a lend can never wait on each other in a circle.
        entityManager.refresh(loan.getMember(), LockModeType.PESSIMISTIC_WRITE);
        // LIB-75 (ADR-001): then lock the title's item row, as a reservation does, so a reservation of the same title
        // at this moment either commits first and gets the returned copy below, or waits and then sees the copy on
        // the shelf and is refused. Member, then item, then copy.
        entityManager.refresh(copy.getItem(), LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(copy, LockModeType.PESSIMISTIC_WRITE);
        if (copy.getState() != CopyState.LOANED) {
            throw new CopyNotOnLoanException(copy.getState());
        }
        // The loan was read before the locks: another desk may have returned it and lent the copy again meanwhile.
        // Read it again, so Loan.returnCopy refuses a loan that is no longer ACTIVE (PR #54 review).
        entityManager.refresh(loan);
        Instant now = clock.instant();
        loan.returnCopy(now);
        BigDecimal amount = finePolicy.fineFor(loan.getMember().getCategory(), loan.getDueAt(), now);
        if (amount.signum() > 0) {
            fines.save(new Fine(loan, amount, now));
        }
        reservations.allocate(copy);
        return loan;
    }

    /**
     * The preview of lending this copy to this member (FS-01 step 2), with the reason the loan would be refused now,
     * if any. The rules are checked again on confirmation.
     */
    @Transactional(readOnly = true)
    public LoanPreview preview(String barcode, String username) {
        Copy copy = copyWithBarcode(barcode);
        Member member = memberWithUsername(username);
        Instant now = clock.instant();
        String refusal = null;
        try {
            checkCanLend(copy, member, now);
        } catch (CopyNotAvailableException | MemberNotEligibleException refused) {
            refusal = refused.getMessage();
        }
        Instant dueAt = policy.dueAt(member.getCategory(), now);
        return new LoanPreview(member.getFullName(), member.getCategory(),
                loans.countByMemberAndStatus(member, LoanStatus.ACTIVE), limits.limitFor(member),
                fines.totalAmount(member, FineStatus.UNPAID), copy.getItem().getTitle(), copy.getBarcode(),
                copy.getState(), LocalDate.ofInstant(dueAt, clock.getZone()), refusal);
    }

    /** Records the return (FS-02) and tells the librarian the fine and where the copy goes next. */
    @Transactional
    public ReturnReceipt recordReturn(String barcode) {
        Loan loan = returnCopy(barcode);
        Copy copy = loan.getCopy();
        BigDecimal fine = fines.findByLoan(loan).map(Fine::getAmount).orElse(BigDecimal.ZERO);
        Optional<Reservation> hold = holds.findByCopyAndStatus(copy, ReservationStatus.READY);
        return new ReturnReceipt(copy.getItem().getTitle(), copy.getBarcode(), fine,
                hold.map(ready -> ready.getMember().getFullName()).orElse(null),
                // LIB-59: the hold ends at a time (SR-08), so the receipt gives the hour too.
                hold.map(ready -> LocalDateTime.ofInstant(ready.getHoldUntil(), clock.getZone())
                        .truncatedTo(ChronoUnit.MINUTES)).orElse(null));
    }

    /**
     * Checks the lending rules and returns the member's READY hold on this copy, if any. The messages come from S1-Q29;
     * the copy checks come before the member checks as a team assumption (LIB-67). Throws the refusal; changes nothing.
     * Shared by {@link #lend} and {@link #preview}.
     */
    private Optional<Reservation> checkCanLend(Copy copy, Member member, Instant now) {
        if (copy.getState() == CopyState.LOANED) {
            throw new CopyNotAvailableException(CopyState.LOANED,
                    "This copy is on loan, due back on " + dueDateOfCurrentLoan(copy) + ".");
        }
        // LIB-67: OQ-09 is still open; this wording is the team's working assumption (2026-12-11).
        if (copy.getState() == CopyState.WITHDRAWN) {
            throw new CopyNotAvailableException(CopyState.WITHDRAWN,
                    "This copy has been withdrawn from circulation and cannot be lent.");
        }
        Optional<Reservation> hold = Optional.empty();
        if (copy.getState() == CopyState.RESERVED) {
            hold = holds.findByCopyAndStatus(copy, ReservationStatus.READY)
                    .filter(ready -> ready.getMember().getId().equals(member.getId()));
            if (hold.isEmpty()) {
                throw new CopyNotAvailableException(CopyState.RESERVED,
                        "This copy is held for another member until " + holdDateOf(copy) + ".");
            }
        }
        // BR-05: an overdue loan or unpaid fines above the threshold, both named in one message (S1-Q29, FS-01).
        long overdue = loans.countByMemberAndStatusAndDueAtBefore(member, LoanStatus.ACTIVE, now);
        BigDecimal unpaid = fines.totalAmount(member, FineStatus.UNPAID);
        boolean finesBlock = fineBlock.blocks(unpaid);
        if (overdue > 0 || finesBlock) {
            String unpaidText = unpaid.setScale(2, RoundingMode.HALF_UP).toPlainString() + " TL unpaid fines";
            String reason = overdue > 0 && finesBlock ? overdue + " overdue item(s) and " + unpaidText
                    : overdue > 0 ? overdue + " overdue item(s)" : unpaidText;
            throw new MemberNotEligibleException(member.getUsername() + " cannot borrow: " + reason + ".");
        }
        long active = loans.countByMemberAndStatus(member, LoanStatus.ACTIVE);
        int limit = limits.limitFor(member);
        if (active >= limit) {
            throw new MemberNotEligibleException(
                    member.getUsername() + " already has " + active + " items on loan (limit " + limit + ").");
        }
        // Every copy state other than AVAILABLE is refused above (LOANED, WITHDRAWN, RESERVED for someone else).
        // The member check Copy.lendTo makes (BR-06), so the preview can report it too.
        if (!member.isActive()) {
            throw new MemberNotEligibleException(member.getUsername(), "the account is inactive");
        }
        return hold;
    }

    private Copy copyWithBarcode(String barcode) {
        return copies.findWithItemByBarcode(barcode)
                .orElseThrow(() -> new UnknownRecordException("No copy with barcode " + barcode + "."));
    }

    private Member memberWithUsername(String username) {
        return members.findByUsername(username)
                .orElseThrow(() -> new UnknownRecordException("No member with username " + username + "."));
    }

    private LocalDate holdDateOf(Copy copy) {
        return holds.findByCopyAndStatus(copy, ReservationStatus.READY)
                .map(ready -> LocalDate.ofInstant(ready.getHoldUntil(), clock.getZone()))
                .orElseThrow();
    }

    private LocalDate dueDateOfCurrentLoan(Copy copy) {
        return loans.findByCopyAndStatus(copy, LoanStatus.ACTIVE)
                .map(loan -> LocalDate.ofInstant(loan.getDueAt(), clock.getZone()))
                .orElseThrow();
    }
}

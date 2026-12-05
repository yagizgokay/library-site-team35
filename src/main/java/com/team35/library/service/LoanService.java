package com.team35.library.service;

import com.team35.library.domain.BorrowingLimitPolicy;
import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyNotAvailableException;
import com.team35.library.domain.CopyNotOnLoanException;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Loan;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberNotEligibleException;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lends and takes back copies at the circulation desk (LIB-29, LIB-33). Time is read only from the injected Clock. */
@Service
public class LoanService {

    private final CopyRepository copies;
    private final MemberRepository members;
    private final LoanRepository loans;
    private final LoanPeriodPolicy policy;
    private final BorrowingLimitPolicy limits;
    private final ReservationService reservations;
    private final Clock clock;

    public LoanService(CopyRepository copies, MemberRepository members, LoanRepository loans,
            LoanPeriodPolicy policy, BorrowingLimitPolicy limits, ReservationService reservations, Clock clock) {
        this.copies = copies;
        this.members = members;
        this.loans = loans;
        this.policy = policy;
        this.limits = limits;
        this.reservations = reservations;
        this.clock = clock;
    }

    /** Lends the copy with this barcode to the member with this username. */
    @Transactional
    public Loan lend(String barcode, String username) {
        Copy copy = copies.findWithItemByBarcode(barcode).orElseThrow();
        Member member = members.findByUsername(username).orElseThrow();
        if (copy.getState() == CopyState.LOANED) {
            throw new CopyNotAvailableException(CopyState.LOANED,
                    "This copy is on loan, due back on " + dueDateOfCurrentLoan(copy));
        }
        Instant now = clock.instant();
        if (loans.existsByMemberAndStatusAndDueAtBefore(member, LoanStatus.ACTIVE, now)) {
            throw new MemberNotEligibleException(member.getUsername(), "has an overdue loan");
        }
        long active = loans.countByMemberAndStatus(member, LoanStatus.ACTIVE);
        int limit = limits.limitFor(member);
        if (active >= limit) {
            throw new MemberNotEligibleException(
                    member.getUsername() + " already has " + active + " items on loan (limit " + limit + ")");
        }
        return loans.save(copy.lendTo(member, now, policy));
    }

    /** Records the return of the copy with this barcode (LIB-33, BR-08). */
    @Transactional
    public Loan returnCopy(String barcode) {
        Copy copy = copies.findWithItemByBarcode(barcode).orElseThrow();
        if (copy.getState() != CopyState.LOANED) {
            throw new CopyNotOnLoanException(copy.getState());
        }
        Loan loan = loans.findByCopyAndStatus(copy, LoanStatus.ACTIVE).orElseThrow();
        loan.returnCopy(clock.instant());
        reservations.allocate(copy);
        return loan;
    }

    private LocalDate dueDateOfCurrentLoan(Copy copy) {
        return loans.findByCopyAndStatus(copy, LoanStatus.ACTIVE)
                .map(loan -> LocalDate.ofInstant(loan.getDueAt(), clock.getZone()))
                .orElseThrow();
    }
}

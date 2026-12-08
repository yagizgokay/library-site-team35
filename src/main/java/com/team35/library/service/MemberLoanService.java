package com.team35.library.service;

import com.team35.library.domain.LoanStatus;
import com.team35.library.repo.LoanRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A member's own current loans (LIB-32, UR-05). */
@Service
public class MemberLoanService {

    private final LoanRepository loans;
    private final Clock clock;

    public MemberLoanService(LoanRepository loans, Clock clock) {
        this.loans = loans;
        this.clock = clock;
    }

    /** The active loans of the member with this username. */
    @Transactional(readOnly = true)
    public List<MemberLoan> currentLoansOf(String username) {
        Instant now = clock.instant();
        return loans.findByMemberUsernameAndStatusOrderByDueAtAsc(username, LoanStatus.ACTIVE).stream()
                .map(loan -> new MemberLoan(
                        loan.getCopy().getItem().getTitle(),
                        loan.getCopy().getBarcode(),
                        LocalDate.ofInstant(loan.getDueAt(), clock.getZone()),
                        loan.getDueAt().isBefore(now)))
                .toList();
    }
}

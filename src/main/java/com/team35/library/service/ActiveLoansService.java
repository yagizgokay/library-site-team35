package com.team35.library.service;

import com.team35.library.domain.Loan;
import com.team35.library.domain.LoanStatus;
import com.team35.library.repo.LoanRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The active loans list for librarians (LIB-78, CR-03, UR-10, SR-19): every copy out on loan, soonest due date first,
 * so overdue loans come first, 20 per page.
 */
@Service
public class ActiveLoansService {

    /** Loans shown on one page of the list. */
    public static final int PAGE_SIZE = 20;

    private final LoanRepository loans;
    private final Clock clock;

    public ActiveLoansService(LoanRepository loans, Clock clock) {
        this.loans = loans;
        this.clock = clock;
    }

    /** One page of the list; a page before the first or past the last shows the first or the last page. */
    @Transactional(readOnly = true)
    public ActiveLoans page(int page) {
        Page<Loan> found = loans.findPageByStatus(LoanStatus.ACTIVE, PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE));
        if (found.getTotalPages() > 0 && found.getNumber() >= found.getTotalPages()) {
            found = loans.findPageByStatus(LoanStatus.ACTIVE, PageRequest.of(found.getTotalPages() - 1, PAGE_SIZE));
        }
        Instant now = clock.instant();
        return new ActiveLoans(found.getContent().stream().map(loan -> toEntry(loan, now)).toList(),
                found.getNumber() + 1, Math.max(found.getTotalPages(), 1), found.getTotalElements());
    }

    private ActiveLoan toEntry(Loan loan, Instant now) {
        return new ActiveLoan(
                LocalDate.ofInstant(loan.getDueAt(), clock.getZone()),
                loan.getDueAt().isBefore(now),
                loan.getCopy().getItem().getTitle(),
                loan.getCopy().getBarcode(),
                loan.getMember().getFullName(),
                loan.getMember().getUsername(),
                LocalDate.ofInstant(loan.getLoanedAt(), clock.getZone()));
    }
}

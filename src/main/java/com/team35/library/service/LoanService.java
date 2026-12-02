package com.team35.library.service;

import com.team35.library.domain.Loan;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** Lends copies at the circulation desk (LIB-29). Time is read only from the injected Clock. */
@Service
public class LoanService {

    private final CopyRepository copies;
    private final MemberRepository members;
    private final LoanRepository loans;
    private final LoanPeriodPolicy policy;
    private final Clock clock;

    public LoanService(CopyRepository copies, MemberRepository members, LoanRepository loans,
            LoanPeriodPolicy policy, Clock clock) {
        this.copies = copies;
        this.members = members;
        this.loans = loans;
        this.policy = policy;
        this.clock = clock;
    }

    /** Lends the copy with this barcode to the member with this username. */
    public Loan lend(String barcode, String username) {
        return null;
    }
}

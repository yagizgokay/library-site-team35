package com.team35.library.domain;

import java.time.Instant;
import java.util.Map;

/** Works out when a loan is due, from the loan period configured for each member category. */
public class LoanPeriodPolicy {

    public LoanPeriodPolicy(Map<MemberCategory, Integer> loanDaysByCategory) {
        // stub: behaviour added test-first (LIB-29)
    }

    public Instant dueAt(MemberCategory category, Instant loanedAt) {
        return null;
    }
}

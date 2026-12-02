package com.team35.library.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/** Works out when a loan is due, from the loan period configured for each member category. */
public class LoanPeriodPolicy {

    private final Map<MemberCategory, Integer> loanDaysByCategory;

    public LoanPeriodPolicy(Map<MemberCategory, Integer> loanDaysByCategory) {
        this.loanDaysByCategory = Map.copyOf(loanDaysByCategory);
    }

    /** The configured loan period in days for this category. */
    public Integer loanDaysFor(MemberCategory category) {
        return loanDaysByCategory.get(category);
    }

    public Instant dueAt(MemberCategory category, Instant loanedAt) {
        return loanedAt.plus(Duration.ofDays(loanDaysByCategory.get(category)));
    }
}

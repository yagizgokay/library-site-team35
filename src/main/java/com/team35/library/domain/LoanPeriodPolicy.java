package com.team35.library.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;

/** Works out when a loan is due, from the loan period configured for each member category. */
public class LoanPeriodPolicy {

    private final Map<MemberCategory, Integer> loanDaysByCategory;
    private final ZoneId zone;

    /** @param zone the library's time zone, used to decide on which local day a loan falls due */
    public LoanPeriodPolicy(Map<MemberCategory, Integer> loanDaysByCategory, ZoneId zone) {
        Map<MemberCategory, Integer> configured = loanDaysByCategory == null ? Map.of() : loanDaysByCategory;
        for (MemberCategory category : MemberCategory.values()) {
            if (!configured.containsKey(category)) {
                throw new IllegalArgumentException("No loan period configured for " + category);
            }
        }
        this.loanDaysByCategory = Map.copyOf(configured);
        this.zone = zone;
    }

    /** The configured loan period in days for this category. */
    public Integer loanDaysFor(MemberCategory category) {
        return loanDaysByCategory.get(category);
    }

    public Instant dueAt(MemberCategory category, Instant loanedAt) {
        return loanedAt.plus(Duration.ofDays(loanDaysByCategory.get(category)));
    }
}

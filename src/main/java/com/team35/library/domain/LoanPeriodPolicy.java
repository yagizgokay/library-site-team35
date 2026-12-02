package com.team35.library.domain;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.Set;

/** Works out when a loan is due, from the loan period configured for each member category. */
public class LoanPeriodPolicy {

    private final Map<MemberCategory, Integer> loanDaysByCategory;
    private final ZoneId zone;
    private final Set<LocalDate> holidays;

    /**
     * @param zone     the library's time zone, used to decide on which local day a loan falls due
     * @param holidays official holidays on which the library is closed
     */
    public LoanPeriodPolicy(Map<MemberCategory, Integer> loanDaysByCategory, ZoneId zone, Set<LocalDate> holidays) {
        Map<MemberCategory, Integer> configured = loanDaysByCategory == null ? Map.of() : loanDaysByCategory;
        for (MemberCategory category : MemberCategory.values()) {
            if (!configured.containsKey(category)) {
                throw new IllegalArgumentException("No loan period configured for " + category);
            }
        }
        this.loanDaysByCategory = Map.copyOf(configured);
        this.zone = zone;
        this.holidays = holidays == null ? Set.of() : Set.copyOf(holidays);
    }

    /** The configured loan period in days for this category. */
    public Integer loanDaysFor(MemberCategory category) {
        return loanDaysByCategory.get(category);
    }

    /**
     * Loan date plus the category's loan period; a due date on a closed day (Sunday or an
     * official holiday, S1-Q35) moves to the next opening day.
     */
    public Instant dueAt(MemberCategory category, Instant loanedAt) {
        ZonedDateTime due = loanedAt.atZone(zone).plusDays(loanDaysByCategory.get(category));
        while (isClosed(due.toLocalDate())) {
            due = due.plusDays(1);
        }
        return due.toInstant();
    }

    private boolean isClosed(LocalDate day) {
        return day.getDayOfWeek() == DayOfWeek.SUNDAY || holidays.contains(day);
    }
}

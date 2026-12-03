package com.team35.library.domain;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;

/** Works out when a loan is due, from the loan period configured for each member category. */
public class LoanPeriodPolicy {

    /** A loan is due at the end of its due day. Whole seconds, so PostgreSQL never rounds it into the next day. */
    private static final LocalTime END_OF_DUE_DAY = LocalTime.of(23, 59, 59);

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
     * The end (23:59:59, library time) of the due day: loan date plus the category's loan period,
     * moved past closed days (Sunday or an official holiday, S1-Q35) to the next opening day.
     */
    public Instant dueAt(MemberCategory category, Instant loanedAt) {
        LocalDate dueDay = loanedAt.atZone(zone).toLocalDate().plusDays(loanDaysByCategory.get(category));
        while (isClosed(dueDay)) {
            dueDay = dueDay.plusDays(1);
        }
        return dueDay.atTime(END_OF_DUE_DAY).atZone(zone).toInstant();
    }

    private boolean isClosed(LocalDate day) {
        return day.getDayOfWeek() == DayOfWeek.SUNDAY || holidays.contains(day);
    }
}

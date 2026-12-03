package com.team35.library.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** LIB-29: loan period by member category (S1-Q10). */
class LoanPeriodPolicyTest {

    // Loan periods from S1-Q10: 14 days, 30 for academic staff.
    private final LoanPeriodPolicy policy = new LoanPeriodPolicy(Map.of(
            MemberCategory.UNDERGRADUATE, 14,
            MemberCategory.GRADUATE, 14,
            MemberCategory.ACADEMIC, 30,
            MemberCategory.ADMINISTRATIVE, 14), ZoneId.of("Europe/Istanbul"), Set.of());

    // Monday 2026-12-07, 10:30 in Istanbul. Both due dates below fall on open weekdays.
    private static final Instant LOANED_AT = Instant.parse("2026-12-07T07:30:00Z");

    // A loan is due at the end of the due day: 23:59:59 in Istanbul is 20:59:59Z.

    @Test
    void undergraduateLoanIsDueFourteenDaysLater() {
        assertThat(policy.dueAt(MemberCategory.UNDERGRADUATE, LOANED_AT))
                .isEqualTo(Instant.parse("2026-12-21T20:59:59Z"));
    }

    @Test
    void academicLoanIsDueThirtyDaysLater() {
        assertThat(policy.dueAt(MemberCategory.ACADEMIC, LOANED_AT))
                .isEqualTo(Instant.parse("2027-01-06T20:59:59Z"));
    }

    @Test
    void configurationWithoutAPeriodForEveryCategoryIsRejected() {
        Map<MemberCategory, Integer> missingAcademic = Map.of(
                MemberCategory.UNDERGRADUATE, 14,
                MemberCategory.GRADUATE, 14,
                MemberCategory.ADMINISTRATIVE, 14);

        assertThatThrownBy(() -> new LoanPeriodPolicy(missingAcademic, ZoneId.of("Europe/Istanbul"), Set.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ACADEMIC");
    }

    @Test
    void dueDateOnASundayMovesToMonday() {
        // Sunday 2026-12-06, 10:30 in Istanbul: 14 days later is Sunday 2026-12-20, when the library is closed (S1-Q35).
        Instant loanedOnSunday = Instant.parse("2026-12-06T07:30:00Z");

        assertThat(policy.dueAt(MemberCategory.UNDERGRADUATE, loanedOnSunday))
                .isEqualTo(Instant.parse("2026-12-21T20:59:59Z"));
    }

    // Made-up test holiday: Monday 2026-12-21 (not a real official holiday).
    private final LoanPeriodPolicy policyWithHoliday = new LoanPeriodPolicy(Map.of(
            MemberCategory.UNDERGRADUATE, 14,
            MemberCategory.GRADUATE, 14,
            MemberCategory.ACADEMIC, 30,
            MemberCategory.ADMINISTRATIVE, 14), ZoneId.of("Europe/Istanbul"), Set.of(LocalDate.parse("2026-12-21")));

    @Test
    void dueDateOnAHolidayMovesToTheNextOpeningDay() {
        assertThat(policyWithHoliday.dueAt(MemberCategory.UNDERGRADUATE, LOANED_AT))
                .isEqualTo(Instant.parse("2026-12-22T20:59:59Z"));
    }

    @Test
    void dueDateOnASundayBeforeAHolidayMovesPastBoth() {
        // Due Sunday 2026-12-20; Monday 2026-12-21 is the holiday, so the next opening day is Tuesday.
        Instant loanedOnSunday = Instant.parse("2026-12-06T07:30:00Z");

        assertThat(policyWithHoliday.dueAt(MemberCategory.UNDERGRADUATE, loanedOnSunday))
                .isEqualTo(Instant.parse("2026-12-22T20:59:59Z"));
    }
}

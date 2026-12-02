package com.team35.library.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** LIB-29: loan period by member category (S1-Q10). */
class LoanPeriodPolicyTest {

    // Loan periods from S1-Q10: 14 days, 30 for academic staff.
    private final LoanPeriodPolicy policy = new LoanPeriodPolicy(Map.of(
            MemberCategory.UNDERGRADUATE, 14,
            MemberCategory.GRADUATE, 14,
            MemberCategory.ACADEMIC, 30,
            MemberCategory.ADMINISTRATIVE, 14));

    // Monday 2026-12-07, 10:30 in Istanbul. Both due dates below fall on open weekdays.
    private static final Instant LOANED_AT = Instant.parse("2026-12-07T07:30:00Z");

    @Test
    void undergraduateLoanIsDueFourteenDaysLater() {
        assertThat(policy.dueAt(MemberCategory.UNDERGRADUATE, LOANED_AT))
                .isEqualTo(Instant.parse("2026-12-21T07:30:00Z"));
    }

    @Test
    void academicLoanIsDueThirtyDaysLater() {
        assertThat(policy.dueAt(MemberCategory.ACADEMIC, LOANED_AT))
                .isEqualTo(Instant.parse("2027-01-06T07:30:00Z"));
    }

    @Test
    void configurationWithoutAPeriodForEveryCategoryIsRejected() {
        Map<MemberCategory, Integer> missingAcademic = Map.of(
                MemberCategory.UNDERGRADUATE, 14,
                MemberCategory.GRADUATE, 14,
                MemberCategory.ADMINISTRATIVE, 14);

        assertThatThrownBy(() -> new LoanPeriodPolicy(missingAcademic))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ACADEMIC");
    }
}

package com.team35.library.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.FinePolicy;
import com.team35.library.domain.MemberCategory;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** The shipped application.yml carries the working-assumption fine tariff from client session 1 (S1-Q11, OQ-03). */
@SpringBootTest
class FinePolicyConfigIT {

    // Due at the end of Monday 2026-12-21 in Istanbul.
    private static final Instant DUE_AT = Instant.parse("2026-12-21T20:59:59Z");

    @Autowired
    private FinePolicy policy;

    @Test
    void shippedTariffGivesEachCategoryItsRateGraceAndCap() {
        // Last day of grace, first fined day and a return late enough to reach the cap, per category.
        assertFines(MemberCategory.UNDERGRADUATE, 1, "0", "10", "200");
        assertFines(MemberCategory.GRADUATE, 2, "0", "5", "150");
        assertFines(MemberCategory.ADMINISTRATIVE, 2, "0", "5", "150");
        assertFines(MemberCategory.ACADEMIC, 5, "0", "2", "100");
    }

    private void assertFines(MemberCategory category, int graceDays, String inGrace, String firstDay, String cap) {
        assertThat(policy.fineFor(category, DUE_AT, daysLate(graceDays))).as(category + " in grace")
                .isEqualByComparingTo(inGrace);
        assertThat(policy.fineFor(category, DUE_AT, daysLate(graceDays + 1))).as(category + " first fined day")
                .isEqualByComparingTo(firstDay);
        assertThat(policy.fineFor(category, DUE_AT, daysLate(365))).as(category + " cap")
                .isEqualByComparingTo(cap);
    }

    /** The same time of day as the due moment, the given number of calendar days later. */
    private static Instant daysLate(int days) {
        return DUE_AT.plusSeconds(days * 86_400L);
    }
}

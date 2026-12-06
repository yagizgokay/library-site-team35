package com.team35.library.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.team35.library.domain.FinePolicy.Tariff;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** LIB-61: the overdue fine per member category (S1-Q11, BR-11). */
class FinePolicyTest {

    // Working-assumption tariff (OQ-03): rate per day, grace period in days, cap per item.
    private final FinePolicy policy = new FinePolicy(Map.of(
            MemberCategory.UNDERGRADUATE, new Tariff(new BigDecimal("10"), 1, new BigDecimal("200")),
            MemberCategory.GRADUATE, new Tariff(new BigDecimal("5"), 2, new BigDecimal("150")),
            MemberCategory.ADMINISTRATIVE, new Tariff(new BigDecimal("5"), 2, new BigDecimal("150")),
            MemberCategory.ACADEMIC, new Tariff(new BigDecimal("2"), 5, new BigDecimal("100"))),
            ZoneId.of("Europe/Istanbul"));

    // Due at the end of Monday 2026-12-21: 23:59:59 in Istanbul is 20:59:59Z (OQ-07).
    private static final Instant DUE_AT = Instant.parse("2026-12-21T20:59:59Z");

    @Test
    void aCopyReturnedOnItsDueDayHasNoFine() {
        Instant lastSecondOfTheDueDay = Instant.parse("2026-12-21T20:59:59Z");

        assertThat(policy.fineFor(MemberCategory.UNDERGRADUATE, DUE_AT, lastSecondOfTheDueDay))
                .isEqualByComparingTo("0");
    }

    @Test
    void anUndergraduateOneDayLateIsWithinTheGracePeriod() {
        Instant tuesday = Instant.parse("2026-12-22T07:30:00Z");

        assertThat(policy.fineFor(MemberCategory.UNDERGRADUATE, DUE_AT, tuesday)).isEqualByComparingTo("0");
    }

    @Test
    void anUndergraduateFourDaysLatePaysThreeDaysAtTenTl() {
        Instant friday = Instant.parse("2026-12-25T07:30:00Z");

        assertThat(policy.fineFor(MemberCategory.UNDERGRADUATE, DUE_AT, friday)).isEqualByComparingTo("30");
    }

    @Test
    void theFineNeverExceedsTheCapOfTheCategory() {
        // 30 days late: (30 - 1) x 10 = 290 TL, capped at 200 TL.
        Instant thirtyDaysLate = Instant.parse("2027-01-20T07:30:00Z");

        assertThat(policy.fineFor(MemberCategory.UNDERGRADUATE, DUE_AT, thirtyDaysLate)).isEqualByComparingTo("200");
    }

    @Test
    void anAcademicFiveDaysLateHasNoFineAndSixDaysLatePaysTwoTl() {
        Instant fiveDaysLate = Instant.parse("2026-12-26T07:30:00Z");
        Instant sixDaysLate = Instant.parse("2026-12-27T07:30:00Z");

        assertThat(policy.fineFor(MemberCategory.ACADEMIC, DUE_AT, fiveDaysLate)).isEqualByComparingTo("0");
        assertThat(policy.fineFor(MemberCategory.ACADEMIC, DUE_AT, sixDaysLate)).isEqualByComparingTo("2");
    }

    @Test
    void lateDaysAreCountedByCalendarDateInLibraryTime() {
        // Working assumption (OQ-10, Q9): every calendar day after the due day counts in full, from 00:00 in
        // Istanbul. 00:00:00 on Wednesday 2026-12-23 is the second late day: (2 - 1) x 10 = 10 TL.
        Instant startOfTheSecondLateDay = Instant.parse("2026-12-22T21:00:00Z");

        assertThat(policy.fineFor(MemberCategory.UNDERGRADUATE, DUE_AT, startOfTheSecondLateDay))
                .isEqualByComparingTo("10");
    }

    @Test
    void configurationWithoutATariffForEveryCategoryIsRejected() {
        Map<MemberCategory, Tariff> missingAcademic = Map.of(
                MemberCategory.UNDERGRADUATE, new Tariff(new BigDecimal("10"), 1, new BigDecimal("200")));

        assertThatThrownBy(() -> new FinePolicy(missingAcademic, ZoneId.of("Europe/Istanbul")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("No fine tariff configured for");
    }
}

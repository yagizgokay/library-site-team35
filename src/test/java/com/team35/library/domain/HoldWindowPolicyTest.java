package com.team35.library.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

/** LIB-34: the hold window, 3 days normally and 48 hours in exam periods (S1-Q18, BR-14). */
class HoldWindowPolicyTest {

    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

    // Synthetic exam period, Monday 2027-01-04 to Friday 2027-01-15 (the real dates are open, OQ-06).
    private final HoldWindowPolicy policy = new HoldWindowPolicy(Duration.ofDays(3), Duration.ofHours(48),
            List.of(new ExamPeriod(LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 15))), ISTANBUL);

    @Test
    void outsideAnExamPeriodTheHoldLastsThreeDays() {
        // Set aside Monday 2026-12-07, 10:30 in Istanbul.
        Instant setAside = Instant.parse("2026-12-07T07:30:00Z");

        assertThat(policy.holdUntil(setAside)).isEqualTo(Instant.parse("2026-12-10T07:30:00Z"));
    }
}

package com.team35.library.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

    @Test
    void insideAnExamPeriodTheHoldLasts48Hours() {
        // Set aside Wednesday 2027-01-06, 10:30 in Istanbul.
        Instant setAside = Instant.parse("2027-01-06T07:30:00Z");

        assertThat(policy.holdUntil(setAside)).isEqualTo(Instant.parse("2027-01-08T07:30:00Z"));
    }

    @Test
    void theFirstAndLastDaysOfTheExamPeriodAreInside() {
        // First day, 00:10 in Istanbul (still 2027-01-03 in UTC), and last day, 23:50 in Istanbul.
        Instant firstDay = Instant.parse("2027-01-03T21:10:00Z");
        Instant lastDay = Instant.parse("2027-01-15T20:50:00Z");

        assertThat(policy.holdUntil(firstDay)).isEqualTo(firstDay.plus(Duration.ofHours(48)));
        assertThat(policy.holdUntil(lastDay)).isEqualTo(lastDay.plus(Duration.ofHours(48)));
    }

    @Test
    void theDayAfterTheExamPeriodIsOutside() {
        // Saturday 2027-01-16, 00:10 in Istanbul (still 2027-01-15 in UTC).
        Instant dayAfter = Instant.parse("2027-01-15T21:10:00Z");

        assertThat(policy.holdUntil(dayAfter)).isEqualTo(dayAfter.plus(Duration.ofDays(3)));
    }

    @Test
    void anExamPeriodMustEndOnOrAfterItsStart() {
        assertThatThrownBy(() -> new ExamPeriod(LocalDate.of(2027, 1, 15), LocalDate.of(2027, 1, 4)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ExamPeriod(null, LocalDate.of(2027, 1, 4)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ExamPeriod(LocalDate.of(2027, 1, 4), null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

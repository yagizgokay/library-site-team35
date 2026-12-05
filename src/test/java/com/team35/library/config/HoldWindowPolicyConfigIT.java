package com.team35.library.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.HoldWindowPolicy;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** The shipped application.yml carries the hold window confirmed in client session 1 (S1-Q18). */
@SpringBootTest
class HoldWindowPolicyConfigIT {

    @Autowired
    private HoldWindowPolicy policy;

    @Test
    void shippedConfigurationHoldsForThreeDaysAndListsNoExamPeriodYet() {
        // Any day: no exam period is configured until the dates are agreed (OQ-06).
        Instant setAside = Instant.parse("2027-01-06T07:30:00Z");

        assertThat(policy.holdUntil(setAside)).isEqualTo(Instant.parse("2027-01-09T07:30:00Z"));
    }
}

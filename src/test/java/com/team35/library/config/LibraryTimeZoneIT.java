package com.team35.library.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.LibrarySiteApplication;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.MemberCategory;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.TimeZone;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * LIB-69: the library works in Europe/Istanbul time (OQ-07) whatever the time zone of the machine or container.
 *
 * <p>The other tests replace the clock with a fixed Istanbul clock, so they cannot see the JVM default. This test
 * starts the application itself while the JVM default is UTC, as it is in the Docker image.
 */
class LibraryTimeZoneIT {

    private TimeZone originalDefault;
    private ConfigurableApplicationContext context;

    @BeforeEach
    void startTheApplicationWithAUtcDefault() {
        originalDefault = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        context = new SpringApplicationBuilder(LibrarySiteApplication.class)
                .properties("server.port=0", "library.hold-expiry.enabled=false")
                .run();
    }

    @AfterEach
    void stopTheApplication() {
        if (context != null) {
            context.close();
        }
        TimeZone.setDefault(originalDefault);
    }

    @Test
    void theClockUsesLibraryTimeNotTheJvmDefault() {
        assertThat(context.getBean(Clock.class).getZone()).isEqualTo(ZoneId.of("Europe/Istanbul"));
    }

    @Test
    void aLoanMadeAfterMidnightInIstanbulCountsFromTheIstanbulDayAndIsDueAtTheEndOfItsIstanbulDueDay() {
        // 2026-12-08T22:30Z is Wednesday 2026-12-09, 01:30 in Istanbul: the loan day is the 9th, not the 8th,
        // and an undergraduate loan is due at 23:59:59 Istanbul on Wednesday 2026-12-23, which is 20:59:59Z.
        LoanPeriodPolicy policy = context.getBean(LoanPeriodPolicy.class);

        assertThat(policy.dueAt(MemberCategory.UNDERGRADUATE, Instant.parse("2026-12-08T22:30:00Z")))
                .isEqualTo(Instant.parse("2026-12-23T20:59:59Z"));
    }
}

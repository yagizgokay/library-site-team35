package com.team35.library.config;

import com.team35.library.domain.BorrowingLimitPolicy;
import com.team35.library.domain.ExamPeriod;
import com.team35.library.domain.FinePolicy;
import com.team35.library.domain.HoldWindowPolicy;
import com.team35.library.domain.LimitByCategory;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.UnpaidFineBlockPolicy;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Builds the circulation policies from the values in application.yml. */
@Configuration
@EnableConfigurationProperties(CirculationPolicyConfig.LibraryProperties.class)
class CirculationPolicyConfig {

    /**
     * The {@code library.*} values: loan period in days per member category (S1-Q10) and the
     * official holidays on which the library is closed (S1-Q35), the borrowing limit per member category (S1-Q09, CR-06) and
     * the hold window with the exam periods (S1-Q18) the fine tariff per member category and the unpaid-fine blocking threshold (S1-Q11).
     */
    @ConfigurationProperties(prefix = "library")
    record LibraryProperties(Map<MemberCategory, Integer> loanDays, List<LocalDate> holidays,
            Map<MemberCategory, Integer> borrowingLimits, Integer holdDays, Integer examHoldHours, List<ExamPeriod> examPeriods,
            Map<MemberCategory, FinePolicy.Tariff> fines, BigDecimal unpaidFineBlockingThreshold) {
    }

    @Bean
    LoanPeriodPolicy loanPeriodPolicy(LibraryProperties properties, Clock clock) {
        Set<LocalDate> holidays = properties.holidays() == null ? Set.of() : Set.copyOf(properties.holidays());
        return new LoanPeriodPolicy(properties.loanDays(), clock.getZone(), holidays);
    }

    @Bean
    BorrowingLimitPolicy borrowingLimitPolicy(LibraryProperties properties) {
        if (properties.borrowingLimits() == null) {
            throw new IllegalStateException("library.borrowing-limits is not configured");
        }
        return new LimitByCategory(properties.borrowingLimits());
    }

    @Bean
    HoldWindowPolicy holdWindowPolicy(LibraryProperties properties, Clock clock) {
        if (properties.holdDays() == null || properties.examHoldHours() == null) {
            throw new IllegalStateException("library.hold-days and library.exam-hold-hours must be configured");
        }
        List<ExamPeriod> examPeriods = properties.examPeriods() == null ? List.of() : properties.examPeriods();
        return new HoldWindowPolicy(Duration.ofDays(properties.holdDays()),
                Duration.ofHours(properties.examHoldHours()), examPeriods, clock.getZone());
    }

    @Bean
    UnpaidFineBlockPolicy unpaidFineBlockPolicy(LibraryProperties properties) {
        if (properties.unpaidFineBlockingThreshold() == null) {
            throw new IllegalStateException("library.unpaid-fine-blocking-threshold is not configured");
        }
        return new UnpaidFineBlockPolicy(properties.unpaidFineBlockingThreshold());
    }

    @Bean
    FinePolicy finePolicy(LibraryProperties properties, Clock clock) {
        return new FinePolicy(properties.fines() == null ? Map.of() : properties.fines(), clock.getZone());
    }
}

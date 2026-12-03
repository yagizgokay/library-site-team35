package com.team35.library.config;

import com.team35.library.domain.BorrowingLimitPolicy;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.SameLimitForEveryMember;
import java.time.Clock;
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
     * official holidays on which the library is closed (S1-Q35) and the borrowing limit (S1-Q09).
     */
    @ConfigurationProperties(prefix = "library")
    record LibraryProperties(Map<MemberCategory, Integer> loanDays, List<LocalDate> holidays,
            Integer borrowingLimit) {
    }

    @Bean
    LoanPeriodPolicy loanPeriodPolicy(LibraryProperties properties, Clock clock) {
        Set<LocalDate> holidays = properties.holidays() == null ? Set.of() : Set.copyOf(properties.holidays());
        return new LoanPeriodPolicy(properties.loanDays(), clock.getZone(), holidays);
    }

    @Bean
    BorrowingLimitPolicy borrowingLimitPolicy(LibraryProperties properties) {
        if (properties.borrowingLimit() == null) {
            throw new IllegalStateException("library.borrowing-limit is not configured");
        }
        return new SameLimitForEveryMember(properties.borrowingLimit());
    }
}

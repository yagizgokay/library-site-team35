package com.team35.library.config;

import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.MemberCategory;
import java.time.Clock;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Builds the circulation policies from the values in application.yml. */
@Configuration
@EnableConfigurationProperties(CirculationPolicyConfig.LibraryProperties.class)
class CirculationPolicyConfig {

    /** The {@code library.*} values: loan period in days per member category (S1-Q10). */
    @ConfigurationProperties(prefix = "library")
    record LibraryProperties(Map<MemberCategory, Integer> loanDays) {
    }

    @Bean
    LoanPeriodPolicy loanPeriodPolicy(LibraryProperties properties, Clock clock) {
        return new LoanPeriodPolicy(properties.loanDays(), clock.getZone());
    }
}

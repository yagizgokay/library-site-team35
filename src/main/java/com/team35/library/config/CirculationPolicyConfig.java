package com.team35.library.config;

import com.team35.library.domain.LoanPeriodPolicy;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Builds the circulation policies from the values in application.yml. */
@Configuration
class CirculationPolicyConfig {

    @Bean
    LoanPeriodPolicy loanPeriodPolicy() {
        return new LoanPeriodPolicy(Map.of());
    }
}

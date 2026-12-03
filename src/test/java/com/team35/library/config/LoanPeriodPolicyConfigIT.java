package com.team35.library.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.MemberCategory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** The shipped application.yml carries the loan periods confirmed in client session 1 (S1-Q10). */
@SpringBootTest
class LoanPeriodPolicyConfigIT {

    @Autowired
    private LoanPeriodPolicy policy;

    @Test
    void shippedConfigurationHasTheConfirmedLoanPeriods() {
        assertThat(policy.loanDaysFor(MemberCategory.UNDERGRADUATE)).isEqualTo(14);
        assertThat(policy.loanDaysFor(MemberCategory.GRADUATE)).isEqualTo(14);
        assertThat(policy.loanDaysFor(MemberCategory.ADMINISTRATIVE)).isEqualTo(14);
        assertThat(policy.loanDaysFor(MemberCategory.ACADEMIC)).isEqualTo(30);
    }
}

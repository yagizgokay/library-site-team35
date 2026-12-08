package com.team35.library.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.UnpaidFineBlockPolicy;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * The shipped application.yml carries the working-assumption blocking threshold of 0 TL (S1-Q11, OQ-05, SR-17): the
 * smallest unpaid amount already blocks, and no unpaid fines do not.
 */
@SpringBootTest
class UnpaidFineBlockPolicyConfigIT {

    @Autowired
    private UnpaidFineBlockPolicy policy;

    @Test
    void shippedThresholdBlocksAnyUnpaidFine() {
        assertThat(policy.blocks(new BigDecimal("0.01"))).as("0.01 TL unpaid").isTrue();
        assertThat(policy.blocks(BigDecimal.ZERO)).as("nothing unpaid").isFalse();
    }
}

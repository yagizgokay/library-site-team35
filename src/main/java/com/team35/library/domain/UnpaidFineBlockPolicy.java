package com.team35.library.domain;

import java.math.BigDecimal;

/**
 * BR-05, SR-04 (S1-Q11): a member whose unpaid fines are above the configured threshold cannot borrow or reserve. The
 * threshold is a working assumption of 0 TL, so any unpaid fine blocks (OQ-05); it is read from configuration (BR-20).
 */
public class UnpaidFineBlockPolicy {

    private final BigDecimal threshold;

    public UnpaidFineBlockPolicy(BigDecimal threshold) {
        this.threshold = threshold;
    }

    /** True if unpaid fines of this total block the member. */
    public boolean blocks(BigDecimal unpaidFines) {
        return unpaidFines.compareTo(threshold) > 0;
    }
}

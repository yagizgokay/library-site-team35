package com.team35.library.service;

import java.util.List;

/** One page of the active loans list (LIB-78). {@code page} counts from 1. */
public record ActiveLoans(List<ActiveLoan> loans, int page, int pageCount, long totalLoans) {

    /** Number of the first loan on this page, counting from 1 (0 when there are none). */
    public long firstShown() {
        return loans.isEmpty() ? 0 : (long) (page - 1) * ActiveLoansService.PAGE_SIZE + 1;
    }

    /** Number of the last loan on this page. */
    public long lastShown() {
        return loans.isEmpty() ? 0 : firstShown() + loans.size() - 1;
    }
}

package com.team35.library.service;

import com.team35.library.domain.CopyState;
import com.team35.library.domain.MemberCategory;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * What the librarian checks before confirming a loan (FS-01 step 2, S1-Q13). Nothing is changed to build it.
 * {@code refusal} is the reason the loan would be refused now, or null if it would go ahead; the rules are checked
 * again on confirmation.
 */
public record LoanPreview(String fullName, MemberCategory category, long activeLoans, int limit,
        BigDecimal unpaidFines, String title, String barcode, CopyState copyState, LocalDate dueDate,
        String refusal) {
}

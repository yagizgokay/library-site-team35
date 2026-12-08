package com.team35.library.service;

import java.time.LocalDate;

/**
 * One current loan as the member sees it on their own loans page (LIB-32, UR-05).
 *
 * @param dueDate the due day in library time (the loan is due at the end of that day)
 * @param overdue true when the end of the due day has passed (SRS §3 Overdue, OQ-07)
 */
public record MemberLoan(String title, String barcode, LocalDate dueDate, boolean overdue) {
}

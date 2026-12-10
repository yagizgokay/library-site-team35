package com.team35.library.service;

import java.time.LocalDate;

/**
 * One copy out on loan in the librarians' list (LIB-78, SR-19). Dates are days in library time.
 *
 * @param overdue true when the end of the due day has passed (SR-04)
 */
public record ActiveLoan(LocalDate dueDate, boolean overdue, String title, String barcode, String memberName,
        String username, LocalDate borrowedOn) {
}

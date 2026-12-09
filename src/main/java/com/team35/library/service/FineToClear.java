package com.team35.library.service;

import java.math.BigDecimal;

/**
 * One unpaid fine shown at the desk before the librarian confirms clearing it (LIB-74, UR-07, SR-18).
 *
 * @param daysLate calendar days in library time between the due day and the return day, as on the member's page
 */
public record FineToClear(long fineId, String username, String fullName, String title, String barcode, long daysLate,
        BigDecimal amount) {
}

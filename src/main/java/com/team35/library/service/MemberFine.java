package com.team35.library.service;

import java.math.BigDecimal;

/**
 * One unpaid fine as the member sees it on their own page (LIB-62, UR-07).
 *
 * @param daysLate calendar days in library time between the due day and the day the copy came back (BR-11, before
 *                 the grace period is taken off)
 * @param amount   the fine in TL
 */
public record MemberFine(String title, String barcode, long daysLate, BigDecimal amount) {
}

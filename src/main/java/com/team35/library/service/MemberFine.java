package com.team35.library.service;

import java.math.BigDecimal;

/**
 * One unpaid fine as the member sees it on their own page (LIB-62, UR-07) and the librarian at the desk (LIB-74).
 *
 * @param fineId   the fine's id, so the desk can clear exactly this fine (LIB-74)
 * @param daysLate calendar days in library time between the due day and the day the copy came back (BR-11, before
 *                 the grace period is taken off)
 * @param amount   the fine in TL
 */
public record MemberFine(long fineId, String title, String barcode, long daysLate, BigDecimal amount) {
}

package com.team35.library.service;

import com.team35.library.domain.WithdrawalReason;

/**
 * What a withdrawal did (LIB-40), for the desk page.
 *
 * @param cancelledReservations waiting reservations cancelled because this was the title's last copy (BR-18)
 */
public record WithdrawalReceipt(String title, String barcode, WithdrawalReason reason, int cancelledReservations) {
}

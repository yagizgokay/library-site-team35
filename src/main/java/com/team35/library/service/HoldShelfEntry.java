package com.team35.library.service;

import java.time.LocalDateTime;

/**
 * One copy on the hold shelf (LIB-41): which copy, for which member and until when it is kept for them, and the
 * reservation it is kept for, so the librarian can cancel it from the list (LIB-80).
 */
public record HoldShelfEntry(Long reservationId, String barcode, String title, String memberName, String username,
        LocalDateTime holdUntil) {
}

package com.team35.library.service;

import java.time.LocalDateTime;

/**
 * What a cancellation did (LIB-36, BR-16), for the page that confirms it.
 *
 * @param barcode the copy that came off the hold shelf, or {@code null} if the reservation was still WAITING
 * @param nextHolder full name of the member the copy now waits for, or {@code null} if it goes back to the shelf
 * @param nextHoldUntil end of the next member's hold, in library time, or {@code null}
 */
public record CancelledReservation(String title, String memberName, String barcode, String nextHolder,
        LocalDateTime nextHoldUntil) {
}

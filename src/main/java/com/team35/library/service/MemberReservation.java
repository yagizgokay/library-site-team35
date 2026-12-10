package com.team35.library.service;

import com.team35.library.domain.ReservationStatus;
import java.time.LocalDateTime;

/**
 * One open reservation as the member sees it on their own page (LIB-72, UR-05).
 *
 * @param queuePosition place in the title's queue, counted from 1, while WAITING; {@code null} when READY
 * @param pickupBy      the hold deadline in library time while READY (BR-14: still valid at that moment);
 *                      {@code null} while WAITING
 */
public record MemberReservation(Long id, String title, ReservationStatus status, Integer queuePosition,
        LocalDateTime pickupBy) {
}

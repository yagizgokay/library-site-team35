package com.team35.library.service;

import java.time.Instant;

/**
 * One catalogue title as a member sees it in search results (S1-Q08). It carries no member data,
 * so a member never sees who holds a copy (S1-Q05, BR-19).
 *
 * @param available     copies on the shelf (AVAILABLE)
 * @param total         copies that are not WITHDRAWN
 * @param earliestDueAt earliest due date of an active loan when no copy is available, otherwise null
 * @param reservable    true when no copy is available and at least one copy is not WITHDRAWN (BR-12)
 */
public record TitleAvailability(String isbn, String title, String author, long available, long total,
        Instant earliestDueAt, boolean reservable) {
}

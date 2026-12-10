package com.team35.library.service;

import java.util.List;

/**
 * Result of a catalogue search: the titles on one page, or a message for the member when there is nothing
 * to show (no match, or no titles at all). {@code page} counts from 1.
 */
public record CatalogueSearch(List<TitleAvailability> titles, String message, int page, int pageCount,
        long totalTitles) {

    /** Number of the first title on this page, counting from 1 (0 when there are none). */
    public long firstShown() {
        return titles.isEmpty() ? 0 : (long) (page - 1) * CatalogueService.PAGE_SIZE + 1;
    }

    /** Number of the last title on this page. */
    public long lastShown() {
        return titles.isEmpty() ? 0 : firstShown() + titles.size() - 1;
    }
}

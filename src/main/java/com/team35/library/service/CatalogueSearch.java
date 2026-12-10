package com.team35.library.service;

import java.util.List;

/**
 * Result of a catalogue search: the titles on one page, or a message for the member when there is nothing
 * to show (no match, or no titles at all). {@code page} counts from 1.
 */
public record CatalogueSearch(List<TitleAvailability> titles, String message, int page, int pageCount,
        long totalTitles) {

    public CatalogueSearch(List<TitleAvailability> titles, String message) {
        this(titles, message, 1, 1, titles.size());
    }
}

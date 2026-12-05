package com.team35.library.service;

import java.util.List;

/**
 * Result of a catalogue search: the matching titles, or a message for the member when there is nothing
 * to show (empty search or no match).
 */
public record CatalogueSearch(List<TitleAvailability> titles, String message) {
}

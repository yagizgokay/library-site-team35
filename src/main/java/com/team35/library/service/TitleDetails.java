package com.team35.library.service;

import com.team35.library.domain.CopyState;
import java.time.Instant;
import java.util.List;

/** One title with its copies for the title page (LIB-79, SR-20). */
public record TitleDetails(TitleAvailability availability, List<CopyLine> copies) {

    /**
     * A copy that is not withdrawn.
     *
     * @param dueAt when the copy is due back, only for a copy on loan
     */
    public record CopyLine(String barcode, CopyState state, Instant dueAt) {
    }
}

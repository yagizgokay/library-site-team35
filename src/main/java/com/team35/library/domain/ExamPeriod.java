package com.team35.library.domain;

import java.time.LocalDate;

/** A date range, both days included, in which the shorter hold window applies (S1-Q18, OQ-06). */
public record ExamPeriod(LocalDate from, LocalDate to) {

    public ExamPeriod {
        if (from == null || to == null || to.isBefore(from)) {
            throw new IllegalArgumentException("An exam period needs a start and an end on or after it");
        }
    }

    boolean contains(LocalDate day) {
        return !day.isBefore(from) && !day.isAfter(to);
    }
}

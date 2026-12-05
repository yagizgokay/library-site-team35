package com.team35.library.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * How long a copy set aside for a reservation is kept on the hold shelf (S1-Q18, BR-14): the normal
 * window, or the shorter one when the copy is set aside on a day inside a configured exam period.
 * The hold is still valid exactly at the deadline.
 */
public class HoldWindowPolicy {

    private final Duration normal;
    private final Duration examPeriod;
    private final List<ExamPeriod> examPeriods;
    private final ZoneId zone;

    public HoldWindowPolicy(Duration normal, Duration examPeriod, List<ExamPeriod> examPeriods, ZoneId zone) {
        this.normal = normal;
        this.examPeriod = examPeriod;
        this.examPeriods = List.copyOf(examPeriods);
        this.zone = zone;
    }

    /** The deadline of a hold that starts at the given moment. */
    public Instant holdUntil(Instant setAsideAt) {
        LocalDate day = LocalDate.ofInstant(setAsideAt, zone);
        boolean inExams = examPeriods.stream().anyMatch(period -> period.contains(day));
        return setAsideAt.plus(inExams ? examPeriod : normal);
    }
}

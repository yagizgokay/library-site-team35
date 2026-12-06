package com.team35.library.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;

/** Works out the simulated fine for an overdue return from the tariff of each member category (S1-Q11, BR-11). */
public class FinePolicy {

    /** Daily rate in TL, grace period in whole days and the cap per item in TL for one member category. */
    public record Tariff(BigDecimal dailyRate, int graceDays, BigDecimal cap) {
    }

    public FinePolicy(Map<MemberCategory, Tariff> tariffs, ZoneId zone) {
    }

    /** The fine in TL for a loan due at {@code dueAt} and returned at {@code returnedAt}; zero when none is due. */
    public BigDecimal fineFor(MemberCategory category, Instant dueAt, Instant returnedAt) {
        return null;
    }
}

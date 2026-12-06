package com.team35.library.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Map;

/**
 * Works out the simulated fine for an overdue return from the tariff of each member category (S1-Q11, BR-11):
 * (days late − grace period) × daily rate, capped per item.
 *
 * <p>Working assumption (OQ-10, Q9): days late are whole calendar days in library time after the due day,
 * so any moment on a calendar day counts as that full day, and Sundays and holidays are counted too.
 */
public class FinePolicy {

    /** Daily rate in TL, grace period in whole days and the cap per item in TL for one member category. */
    public record Tariff(BigDecimal dailyRate, int graceDays, BigDecimal cap) {
    }

    private final Map<MemberCategory, Tariff> tariffs;
    private final ZoneId zone;

    public FinePolicy(Map<MemberCategory, Tariff> tariffs, ZoneId zone) {
        for (MemberCategory category : MemberCategory.values()) {
            if (!tariffs.containsKey(category)) {
                throw new IllegalArgumentException("No fine tariff configured for " + category);
            }
        }
        this.tariffs = Map.copyOf(tariffs);
        this.zone = zone;
    }

    /** The fine in TL for a loan due at {@code dueAt} and returned at {@code returnedAt}; zero when none is due. */
    public BigDecimal fineFor(MemberCategory category, Instant dueAt, Instant returnedAt) {
        Tariff tariff = tariffs.get(category);
        long daysLate = ChronoUnit.DAYS.between(LocalDate.ofInstant(dueAt, zone), LocalDate.ofInstant(returnedAt, zone));
        long chargedDays = daysLate - tariff.graceDays();
        if (chargedDays <= 0) {
            return BigDecimal.ZERO;
        }
        return tariff.dailyRate().multiply(BigDecimal.valueOf(chargedDays)).min(tariff.cap());
    }
}

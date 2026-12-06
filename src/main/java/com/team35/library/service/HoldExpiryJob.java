package com.team35.library.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs hold expiry on a schedule (LIB-37, SR-09, review V-16): every {@code library.hold-expiry.interval}, holds past
 * their deadline expire without anyone touching the copy. A hold can therefore outlive its deadline by at most one
 * interval. Switched off with {@code library.hold-expiry.enabled=false} (the integration tests do this and call
 * {@link ReservationService#expireHolds()} directly with a fixed Clock).
 */
@Component
@ConditionalOnProperty(name = "library.hold-expiry.enabled", havingValue = "true", matchIfMissing = true)
public class HoldExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(HoldExpiryJob.class);

    private final ReservationService reservations;

    public HoldExpiryJob(ReservationService reservations) {
        this.reservations = reservations;
    }

    @Scheduled(fixedDelayString = "${library.hold-expiry.interval:PT5M}",
            initialDelayString = "${library.hold-expiry.initial-delay:PT1M}")
    public void expireHolds() {
        int expired = reservations.expireHolds();
        if (expired > 0) {
            log.info("Expired {} uncollected hold(s)", expired);
        }
    }
}

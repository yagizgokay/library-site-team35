package com.team35.library.service;

import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationStatus;
import com.team35.library.repo.ReservationRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The hold shelf for librarians (LIB-41, UR-02, UR-04): every copy set aside for a member (READY reservation), so the
 * librarian can hand it out and clear lapsed holds. Holds that expired (SR-09) are no longer READY and are not listed.
 */
@Service
public class HoldShelfService {

    private final ReservationRepository reservations;
    private final Clock clock;

    public HoldShelfService(ReservationRepository reservations, Clock clock) {
        this.reservations = reservations;
        this.clock = clock;
    }

    /** The copies on the hold shelf, soonest pickup deadline first. */
    @Transactional(readOnly = true)
    public List<HoldShelfEntry> copiesOnTheShelf() {
        return reservations.findByStatusOrderByHoldUntilAscIdAsc(ReservationStatus.READY).stream()
                .map(this::toEntry)
                .toList();
    }

    private HoldShelfEntry toEntry(Reservation hold) {
        return new HoldShelfEntry(hold.getId(), hold.getCopy().getBarcode(), hold.getItem().getTitle(),
                hold.getMember().getFullName(), hold.getMember().getUsername(),
                LocalDateTime.ofInstant(hold.getHoldUntil(), clock.getZone()));
    }
}

package com.team35.library.service;

import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationStatus;
import com.team35.library.repo.ReservationRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A member's own open reservations (LIB-72, UR-05, SR-13). The member sees their place in each queue, never who is
 * ahead (S1-Q05).
 */
@Service
public class MemberReservationService {

    private static final EnumSet<ReservationStatus> OPEN = EnumSet.of(ReservationStatus.WAITING, ReservationStatus.READY);

    private final ReservationRepository reservations;
    private final Clock clock;

    public MemberReservationService(ReservationRepository reservations, Clock clock) {
        this.reservations = reservations;
        this.clock = clock;
    }

    /** The open (WAITING or READY) reservations of the member with this username, oldest first. */
    @Transactional(readOnly = true)
    public List<MemberReservation> openReservationsOf(String username) {
        return reservations.findByMemberUsernameAndStatusInOrderByReservedAtAscIdAsc(username, OPEN).stream()
                .map(this::toMemberReservation)
                .toList();
    }

    private MemberReservation toMemberReservation(Reservation reservation) {
        if (reservation.getStatus() == ReservationStatus.READY) {
            return new MemberReservation(reservation.getId(), reservation.getItem().getTitle(),
                    ReservationStatus.READY, null,
                    LocalDateTime.ofInstant(reservation.getHoldUntil(), clock.getZone()));
        }
        // Counted as in ReservationService.queuePosition: waiting reservations of the title made before this one.
        long ahead = reservations.countByItemAndStatusAndReservedAtBefore(
                reservation.getItem(), ReservationStatus.WAITING, reservation.getReservedAt());
        return new MemberReservation(reservation.getId(), reservation.getItem().getTitle(),
                ReservationStatus.WAITING, (int) ahead + 1, null);
    }
}

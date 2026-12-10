package com.team35.library.repo;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Item;
import com.team35.library.domain.Member;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    /** Loads the reservation together with its item and member, so they can be read outside a transaction. */
    @EntityGraph(attributePaths = {"item", "member"})
    Optional<Reservation> findWithItemAndMemberById(Long id);

    /** How many reservations of this title in this status were made before the given moment, for the queue position. */
    long countByItemAndStatusAndReservedAtBefore(Item item, ReservationStatus status, Instant moment);

    /** True if the member has a reservation of the item in one of these statuses, for example an open one (S1-Q14). */
    boolean existsByMemberAndItemAndStatusIn(Member member, Item item, Collection<ReservationStatus> statuses);

    /** How many reservations in these statuses the member has, for example open ones for the ceiling (S1-Q15). */
    long countByMemberAndStatusIn(Member member, Collection<ReservationStatus> statuses);

    /** The title's reservations in this status in queue order: reservation time, then id for equal times (BR-09, BR-10). */
    @EntityGraph(attributePaths = {"member"})
    List<Reservation> findByItemAndStatusOrderByReservedAtAscIdAsc(Item item, ReservationStatus status);

    /** Reservations in this status whose hold deadline is strictly before the given moment (BR-14: valid at the deadline). */
    @EntityGraph(attributePaths = {"copy", "copy.item"})
    List<Reservation> findByStatusAndHoldUntilBefore(ReservationStatus status, Instant moment);

    /** A member's reservations in these statuses with their titles, oldest first, for the member's own page (LIB-72). */
    @EntityGraph(attributePaths = {"item"})
    List<Reservation> findByMemberUsernameAndStatusInOrderByReservedAtAscIdAsc(String username,
            Collection<ReservationStatus> statuses);

    /** Reservations in this status with their copy, title and member, soonest hold deadline first (LIB-41). */
    @EntityGraph(attributePaths = {"copy", "item", "member"})
    List<Reservation> findByStatusOrderByHoldUntilAscIdAsc(ReservationStatus status);

    /** The reservation that holds this copy in the given status, for example READY on the hold shelf. */
    @EntityGraph(attributePaths = {"member"})
    Optional<Reservation> findByCopyAndStatus(Copy copy, ReservationStatus status);
}

package com.team35.library.repo;

import com.team35.library.domain.Reservation;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    /** Loads the reservation together with its item and member, so they can be read outside a transaction. */
    @EntityGraph(attributePaths = {"item", "member"})
    Optional<Reservation> findWithItemAndMemberById(Long id);
}

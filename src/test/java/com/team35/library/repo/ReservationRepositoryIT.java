package com.team35.library.repo;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationStatus;
import com.team35.library.domain.Role;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Runs against the Flyway schema (V1 to V6, ddl-auto=validate). */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ReservationRepositoryIT {

    @Autowired
    private ItemRepository items;

    @Autowired
    private CopyRepository copies;

    @Autowired
    private MemberRepository members;

    @Autowired
    private ReservationRepository reservations;

    @AfterEach
    void cleanUp() {
        reservations.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    @Test
    void readyReservationIsStoredWithItsCopyAndDeadlineAndTheCopyIsReserved() {
        Item item = items.save(new Item("9780000000001", "Synthetic Title", "Test Author"));
        Copy copy = copies.save(new Copy(item, "BC-0001"));
        Member member = members.save(
                new Member("ug.student1", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        Reservation reservation = reservations.save(
                new Reservation(item, member, Instant.parse("2026-12-01T09:00:00Z")));
        Instant holdUntil = Instant.parse("2026-12-10T07:30:00Z");

        reservation.setAside(copy, holdUntil);
        reservations.save(reservation);
        copies.save(copy);

        Reservation found = reservations.findWithItemAndMemberById(reservation.getId()).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(found.getHoldUntil()).isEqualTo(holdUntil);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState())
                .isEqualTo(CopyState.RESERVED);
    }
}

package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationNotAllowedException;
import com.team35.library.domain.ReservationStatus;
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import com.team35.library.repo.ReservationRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** LIB-36: cancelling a reservation (UR-04, BR-16, SR-11), with the real schema and a fixed clock. */
@SpringBootTest
class ReservationCancelIT {

    // Tuesday 2026-12-08, 10:00 in Istanbul; no exam period is configured, so a new hold lasts 3 days.
    private static final Instant NOW = Instant.parse("2026-12-08T07:00:00Z");

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneId.of("Europe/Istanbul"));
        }
    }

    @Autowired
    private ReservationService service;

    @Autowired
    private ItemRepository items;

    @Autowired
    private CopyRepository copies;

    @Autowired
    private MemberRepository members;

    @Autowired
    private LoanRepository loans;

    @Autowired
    private ReservationRepository reservations;

    private Item item;

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000003601", "Synthetic Cancel Title", "Test Author"));
        members.save(new Member("cancel.owner", "Cancel Owner", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        members.save(new Member("cancel.other", "Cancel Other", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    private Member member(String username) {
        return members.findByUsername(username).orElseThrow();
    }

    private Reservation waiting(String username, int hoursAgo) {
        return reservations.save(new Reservation(item, member(username), NOW.minus(Duration.ofHours(hoursAgo))));
    }

    /** A copy on the hold shelf for the member until two days from now. */
    private Reservation ready(String barcode, String username) {
        Copy copy = copies.save(new Copy(item, barcode));
        Reservation reservation = new Reservation(item, member(username), NOW.minus(Duration.ofDays(5)));
        reservation.setAside(copy, NOW.plus(Duration.ofDays(2)));
        copies.save(copy);
        return reservations.save(reservation);
    }

    private ReservationStatus statusOf(Reservation reservation) {
        return reservations.findById(reservation.getId()).orElseThrow().getStatus();
    }

    @Test
    void aMemberCancelsTheirOwnWaitingReservation() {
        Reservation mine = waiting("cancel.owner", 5);

        service.cancelOwn(mine.getId(), "cancel.owner");

        assertThat(statusOf(mine)).isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void aMemberCancelsTheirOwnReadyReservation() {
        Reservation mine = ready("BC-3601", "cancel.owner");

        service.cancelOwn(mine.getId(), "cancel.owner");

        assertThat(statusOf(mine)).isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void aMemberCannotCancelAnotherMembersReservationAndNothingChanges() {
        Reservation theirs = waiting("cancel.other", 5);
        Reservation theirReady = ready("BC-3602", "cancel.other");

        assertThatThrownBy(() -> service.cancelOwn(theirs.getId(), "cancel.owner"))
                .isInstanceOf(UnknownRecordException.class)
                .hasMessage("No reservation " + theirs.getId() + ".");
        assertThatThrownBy(() -> service.cancelOwn(theirReady.getId(), "cancel.owner"))
                .isInstanceOf(UnknownRecordException.class);

        assertThat(statusOf(theirs)).isEqualTo(ReservationStatus.WAITING);
        assertThat(statusOf(theirReady)).isEqualTo(ReservationStatus.READY);
        assertThat(copies.findWithItemByBarcode("BC-3602").orElseThrow().getState()).isEqualTo(CopyState.RESERVED);
    }

    @Test
    void aLibrarianCancelsAnyMembersReservation() {
        Reservation waiting = waiting("cancel.other", 5);
        Reservation ready = ready("BC-3603", "cancel.owner");

        service.cancelAny(waiting.getId());
        service.cancelAny(ready.getId());

        assertThat(statusOf(waiting)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(statusOf(ready)).isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void aReservationThatIsNoLongerOpenCannotBeCancelledAgain() {
        Reservation mine = waiting("cancel.owner", 5);
        service.cancelOwn(mine.getId(), "cancel.owner");

        assertThatThrownBy(() -> service.cancelOwn(mine.getId(), "cancel.owner"))
                .isInstanceOf(ReservationNotAllowedException.class)
                .hasMessage("This reservation is no longer open, so it cannot be cancelled.");
        assertThatThrownBy(() -> service.cancelAny(mine.getId()))
                .isInstanceOf(ReservationNotAllowedException.class);
    }
}

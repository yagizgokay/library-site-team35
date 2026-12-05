package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.MemberNotEligibleException;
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
import org.springframework.jdbc.core.JdbcTemplate;

/** LIB-35: reserving a title through the service, with the real schema and a fixed clock. */
@SpringBootTest
class ReservationServiceIT {

    // Monday 2026-12-07, 10:30 in Istanbul.
    private static final Instant NOW = Instant.parse("2026-12-07T07:30:00Z");
    private static final String ISBN = "9780000000001";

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
    private LoanService loanService;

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

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private LoanPeriodPolicy policy;

    @BeforeEach
    void seed() {
        // The title's only copy is on loan to another member, so no copy is on the shelf.
        Item item = items.save(new Item(ISBN, "Synthetic Title", "Test Author"));
        copies.save(new Copy(item, "BC-0001"));
        members.save(new Member("ug.borrower", "Synthetic Borrower", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        members.save(new Member("ug.student1", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        loanService.lend("BC-0001", "ug.borrower");
    }

    @AfterEach
    void cleanUp() {
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    @Test
    void reservingATitleWithNoCopyOnTheShelfStoresAWaitingReservationDatedByTheClock() {
        Reservation reservation = service.reserve(ISBN, "ug.student1");

        assertThat(reservation).as("the service returns the new reservation").isNotNull();
        Reservation stored = reservations.findWithItemAndMemberById(reservation.getId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(ReservationStatus.WAITING);
        assertThat(stored.getItem().getIsbn()).isEqualTo(ISBN);
        assertThat(stored.getMember().getUsername()).isEqualTo("ug.student1");
        assertThat(stored.getReservedAt()).isEqualTo(NOW);
    }

    @Test
    void aReservationSeesItsPlaceInTheQueueOrderedByReservationTime() {
        // Another member reserved the same title an hour earlier.
        Member earlier = members.save(
                new Member("ug.student2", "Second Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        Reservation first = reservations.save(
                new Reservation(items.findByIsbn(ISBN).orElseThrow(), earlier, NOW.minus(Duration.ofHours(1))));

        Reservation second = service.reserve(ISBN, "ug.student1");

        assertThat(service.queuePosition(first.getId())).as("the earlier reservation is first").isEqualTo(1);
        assertThat(service.queuePosition(second.getId())).as("the later reservation is second").isEqualTo(2);
    }

    @Test
    void aTitleWithACopyOnTheShelfCannotBeReservedAndNothingChanges() {
        // A second copy of the title is AVAILABLE, so the member should borrow it at the desk instead.
        copies.save(new Copy(items.findByIsbn(ISBN).orElseThrow(), "BC-0002"));

        assertThatThrownBy(() -> service.reserve(ISBN, "ug.student1"))
                .as("a title with an AVAILABLE copy must not be reservable")
                .isInstanceOf(ReservationNotAllowedException.class);

        assertThat(reservations.count()).isZero();
    }

    @Test
    void aTitleWhoseCopiesAreAllWithdrawnCannotBeReservedAndNothingChanges() {
        // A second title whose only copy is withdrawn. There is no withdraw operation yet (LIB-40),
        // so the copy is marked withdrawn directly in the database.
        Item withdrawnTitle = items.save(new Item("9780000000002", "Withdrawn Title", "Test Author"));
        copies.save(new Copy(withdrawnTitle, "BC-0101"));
        jdbc.update("UPDATE copies SET state = 'WITHDRAWN' WHERE barcode = 'BC-0101'");

        assertThatThrownBy(() -> service.reserve("9780000000002", "ug.student1"))
                .isInstanceOf(ReservationNotAllowedException.class);

        assertThat(reservations.count()).isZero();
    }

    @Test
    void aMemberWhoHasTheTitleOnLoanCannotReserveItAndNothingChanges() {
        // ug.borrower already has the title's only copy on loan (see seed).
        assertThatThrownBy(() -> service.reserve(ISBN, "ug.borrower"))
                .isInstanceOf(ReservationNotAllowedException.class);

        assertThat(reservations.count()).isZero();
    }

    @Test
    void aMemberWhoAlreadyReservedTheTitleCannotReserveItAgainAndNothingChanges() {
        service.reserve(ISBN, "ug.student1");

        assertThatThrownBy(() -> service.reserve(ISBN, "ug.student1"))
                .isInstanceOf(ReservationNotAllowedException.class);

        assertThat(reservations.count()).isEqualTo(1);
    }

    @Test
    void aMemberWithFiveOpenReservationsCannotReserveAndNothingChanges() {
        // Five open reservations of other titles: four waiting and one ready on the hold shelf.
        Member member = members.findByUsername("ug.student1").orElseThrow();
        reserveOtherTitles(member, 5);
        // A READY reservation holds a copy of its title until a deadline (V6, LIB-34).
        jdbc.update("UPDATE reservations SET status = 'READY',"
                + " copy_id = (SELECT MIN(c.id) FROM copies c WHERE c.item_id = reservations.item_id),"
                + " hold_until = ? WHERE id = (SELECT MIN(id) FROM reservations)",
                java.sql.Timestamp.from(NOW.plus(Duration.ofDays(3))));

        assertThatThrownBy(() -> service.reserve(ISBN, "ug.student1"))
                .isInstanceOf(ReservationNotAllowedException.class);

        assertThat(reservations.count()).isEqualTo(5);
    }

    @Test
    void aMemberWithFourOpenReservationsCanStillReserve() {
        Member member = members.findByUsername("ug.student1").orElseThrow();
        reserveOtherTitles(member, 4);

        service.reserve(ISBN, "ug.student1");

        assertThat(reservations.count()).isEqualTo(5);
    }

    /** Saves a waiting reservation of {@code count} other titles for the member; each title's copy is on loan. */
    private void reserveOtherTitles(Member member, int count) {
        for (int i = 1; i <= count; i++) {
            Item other = items.save(new Item("97800000001" + i + "0", "Other Title " + i, "Test Author"));
            copies.save(new Copy(other, "BC-02" + i + "0"));
            jdbc.update("UPDATE copies SET state = 'LOANED' WHERE barcode = ?", "BC-02" + i + "0");
            reservations.save(new Reservation(other, member, NOW.minus(Duration.ofDays(i))));
        }
    }

    @Test
    void anInactiveMemberCannotReserveAndNothingChanges() {
        Member member = members.findByUsername("ug.student1").orElseThrow();
        member.deactivate();
        members.save(member);

        assertThatThrownBy(() -> service.reserve(ISBN, "ug.student1"))
                .isInstanceOf(MemberNotEligibleException.class);

        assertThat(reservations.count()).isZero();
    }

    @Test
    void aMemberWithAnOverdueLoanCannotReserveAndNothingChanges() {
        // A copy of another title lent 20 days ago to the same undergraduate: due 6 days ago, still not returned.
        Copy older = copies.save(new Copy(items.save(new Item("9780000000003", "Older Title", "Test Author")), "BC-0301"));
        Member member = members.findByUsername("ug.student1").orElseThrow();
        loans.save(older.lendTo(member, NOW.minus(Duration.ofDays(20)), policy));
        copies.save(older);

        assertThatThrownBy(() -> service.reserve(ISBN, "ug.student1"))
                .isInstanceOf(MemberNotEligibleException.class);

        assertThat(reservations.count()).isZero();
    }
}

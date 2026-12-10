package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyNotAvailableException;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.MemberNotEligibleException;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Reservation;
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

/** LIB-34: a returned copy goes to the first eligible reservation (BR-09, BR-10, BR-14). */
@SpringBootTest
class ReturnAllocationIT {

    // Monday 2026-12-07, 10:30 in Istanbul; no exam period is configured.
    private static final Instant NOW = Instant.parse("2026-12-07T07:30:00Z");

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneId.of("Europe/Istanbul"));
        }
    }

    @Autowired
    private LoanService loanService;

    @Autowired
    private ReservationService reservationService;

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
    private LoanPeriodPolicy policy;

    private Item item;

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000000001", "Synthetic Title", "Test Author"));
        members.save(new Member("borrower", "Synthetic Borrower", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        members.save(new Member("first.waiter", "First Waiter", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        members.save(new Member("second.waiter", "Second Waiter", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        lendCopy("BC-0001", "borrower");
    }

    @AfterEach
    void cleanUp() {
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    /** Lends a new copy of the item to the member, three days ago. */
    private void lendCopy(String barcode, String username) {
        Copy copy = copies.save(new Copy(item, barcode));
        loans.save(copy.lendTo(members.findByUsername(username).orElseThrow(), NOW.minus(Duration.ofDays(3)), policy));
        copies.save(copy);
    }

    /** A WAITING reservation of the item made the given number of hours ago. */
    private Reservation waiting(String username, int hoursAgo) {
        return reservations.save(new Reservation(item,
                members.findByUsername(username).orElseThrow(), NOW.minus(Duration.ofHours(hoursAgo))));
    }

    private Reservation reload(Reservation reservation) {
        return reservations.findById(reservation.getId()).orElseThrow();
    }

    @Test
    void theOldestWaiterGetsTheReturnedCopyForThreeDays() {
        Reservation first = waiting("first.waiter", 48);
        Reservation second = waiting("second.waiter", 24);

        loanService.returnCopy("BC-0001");

        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(reload(first).getHoldUntil()).isEqualTo(NOW.plus(Duration.ofDays(3)));
        assertThat(reload(second).getStatus()).isEqualTo(ReservationStatus.WAITING);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState()).isEqualTo(CopyState.RESERVED);
    }

    @Test
    void aWaiterAtTheBorrowingLimitIsSkippedAndKeepsTheirPlace() {
        // The three loans are copies of the reserved title, so the LIB-34 rule (title already on loan) also skips this
        // waiter; aWaiterAtTheBorrowingLimitWithOtherTitlesIsSkipped checks the limit on its own (LIB-51).
        Reservation first = waiting("first.waiter", 48);
        Reservation second = waiting("second.waiter", 24);
        lendCopy("BC-0101", "first.waiter");
        lendCopy("BC-0102", "first.waiter");
        lendCopy("BC-0103", "first.waiter");

        loanService.returnCopy("BC-0001");

        assertThat(reload(second).getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.WAITING);
        assertThat(reservationService.queuePosition(first.getId())).isEqualTo(1);
    }

    /**
     * LIB-51 (fault F04 in docs/evidence/fault-injection.md): a waiter whose three loans are of other titles is at the
     * borrowing limit (S1-Q17), so the returned copy goes to the next waiter.
     */
    @Test
    void aWaiterAtTheBorrowingLimitWithOtherTitlesIsSkipped() {
        Reservation first = waiting("first.waiter", 48);
        Reservation second = waiting("second.waiter", 24);
        Member firstWaiter = members.findByUsername("first.waiter").orElseThrow();
        for (int n = 1; n <= 3; n++) {
            Copy other = copies.save(new Copy(items.save(new Item("978000000051" + n, "Synthetic Other " + n,
                    "Test Author")), "BC-051" + n));
            loans.save(other.lendTo(firstWaiter, NOW.minus(Duration.ofDays(3)), policy));
            copies.save(other);
        }

        loanService.returnCopy("BC-0001");

        assertThat(reload(second).getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.WAITING);
        assertThat(reservationService.queuePosition(first.getId())).isEqualTo(1);
    }

    @Test
    void anInactiveWaiterIsSkipped() {
        Reservation first = waiting("first.waiter", 48);
        Reservation second = waiting("second.waiter", 24);
        Member inactive = members.findByUsername("first.waiter").orElseThrow();
        inactive.deactivate();
        members.save(inactive);

        loanService.returnCopy("BC-0001");

        assertThat(reload(second).getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.WAITING);
    }

    @Test
    void aWaiterBlockedByAnOverdueLoanIsSkipped() {
        Reservation first = waiting("first.waiter", 48);
        Reservation second = waiting("second.waiter", 24);
        // Lent 20 days ago to the undergraduate: due 6 days ago, still not returned (BR-05).
        Copy overdue = copies.save(new Copy(item, "BC-0201"));
        loans.save(overdue.lendTo(members.findByUsername("first.waiter").orElseThrow(),
                NOW.minus(Duration.ofDays(20)), policy));
        copies.save(overdue);

        loanService.returnCopy("BC-0001");

        assertThat(reload(second).getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.WAITING);
    }

    @Test
    void withNoEligibleWaiterTheCopyGoesBackToTheShelf() {
        Reservation first = waiting("first.waiter", 48);
        Member inactive = members.findByUsername("first.waiter").orElseThrow();
        inactive.deactivate();
        members.save(inactive);

        loanService.returnCopy("BC-0001");

        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.WAITING);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState()).isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void twoCopiesReturnedAtTheSameTimeGoToTwoDifferentWaiters() {
        // Both returns are recorded at the same clock instant (S1-Q28, BR-10).
        lendCopy("BC-0002", "borrower");
        Reservation first = waiting("first.waiter", 48);
        Reservation second = waiting("second.waiter", 24);

        loanService.returnCopy("BC-0001");
        loanService.returnCopy("BC-0002");

        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(reload(second).getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(reservations.findWithItemAndMemberById(first.getId()).orElseThrow().getCopy().getId())
                .isNotEqualTo(reservations.findWithItemAndMemberById(second.getId()).orElseThrow().getCopy().getId());
    }

    @Test
    void withOneEligibleWaiterTheSecondReturnedCopyGoesBackToTheShelf() {
        lendCopy("BC-0002", "borrower");
        Reservation first = waiting("first.waiter", 48);

        loanService.returnCopy("BC-0001");
        loanService.returnCopy("BC-0002");

        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState()).isEqualTo(CopyState.RESERVED);
        assertThat(copies.findWithItemByBarcode("BC-0002").orElseThrow().getState()).isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void reservationsMadeAtTheSameMomentAreServedInTheOrderTheyWereStored() {
        // Equal reservation times share a queue position; allocation breaks the tie by id (BR-10).
        Reservation first = waiting("first.waiter", 24);
        Reservation second = waiting("second.waiter", 24);

        loanService.returnCopy("BC-0001");

        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(reload(second).getStatus()).isEqualTo(ReservationStatus.WAITING);
    }

    @Test
    void theMemberWhoseReservationHoldsTheCopyCanBorrowItAndTheReservationIsFulfilled() {
        Reservation first = waiting("first.waiter", 48);
        loanService.returnCopy("BC-0001");

        assertThatCode(() -> loanService.lend("BC-0001", "first.waiter"))
                .as("the member whose reservation holds the copy may borrow it")
                .doesNotThrowAnyException();

        assertThat(loans.findByCopyAndStatus(copies.findWithItemByBarcode("BC-0001").orElseThrow(), LoanStatus.ACTIVE))
                .isPresent();
        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.FULFILLED);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState()).isEqualTo(CopyState.LOANED);
    }

    @Test
    void aReservedCopyCannotBeLentToAnotherMemberAndNothingChanges() {
        Reservation first = waiting("first.waiter", 48);
        loanService.returnCopy("BC-0001");

        // S1-Q29: held for three days from Monday 2026-12-07 10:30, so until Thursday 2026-12-10 (BR-14).
        assertThatThrownBy(() -> loanService.lend("BC-0001", "second.waiter"))
                .isInstanceOf(CopyNotAvailableException.class)
                .hasMessage("This copy is held for another member until 2026-12-10.");

        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState()).isEqualTo(CopyState.RESERVED);
    }

    @Test
    void aWaiterWhoAlreadyHasTheTitleOnLoanIsSkipped() {
        // PR #20 review: the first waiter borrowed another copy of the title after reserving it (S1-Q14, BR-12).
        Reservation first = waiting("first.waiter", 48);
        Reservation second = waiting("second.waiter", 24);
        lendCopy("BC-0301", "first.waiter");

        loanService.returnCopy("BC-0001");

        assertThat(reload(second).getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.WAITING);
    }

    @Test
    void anInactiveHolderIsRefusedAndTheHoldStaysOnTheShelf() {
        // PR #20 review: collect changes the reservation and copy before lendTo refuses; the transaction must undo it.
        Reservation first = waiting("first.waiter", 48);
        loanService.returnCopy("BC-0001");
        Member holder = members.findByUsername("first.waiter").orElseThrow();
        holder.deactivate();
        members.save(holder);

        assertThatThrownBy(() -> loanService.lend("BC-0001", "first.waiter"))
                .isInstanceOf(MemberNotEligibleException.class);

        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState()).isEqualTo(CopyState.RESERVED);
        assertThat(loans.findByCopyAndStatus(copies.findWithItemByBarcode("BC-0001").orElseThrow(), LoanStatus.ACTIVE))
                .isEmpty();
    }
}

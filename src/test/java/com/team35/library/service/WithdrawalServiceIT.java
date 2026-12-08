package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationStatus;
import com.team35.library.domain.Role;
import com.team35.library.domain.WithdrawalNotAllowedException;
import com.team35.library.domain.WithdrawalReason;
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

/** LIB-40: withdrawing copies through the service, with the real schema and a fixed clock (BR-17, BR-18, SR-16). */
@SpringBootTest
class WithdrawalServiceIT {

    // Tuesday 2026-12-08, 10:00 in Istanbul.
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
    private WithdrawalService service;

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
    private Member student;
    private Member waiter;

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000004011", "Synthetic Withdrawn Title", "Test Author"));
        student = members.save(new Member("wd.student", "Withdrawal Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        waiter = members.save(new Member("wd.waiter", "Withdrawal Waiter", MemberCategory.GRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    private Copy onLoan(String barcode) {
        Copy copy = copies.save(new Copy(item, barcode));
        loans.save(copy.lendTo(student, NOW.minus(Duration.ofDays(2)), policy));
        return copies.save(copy);
    }

    private Reservation waiting(Member member, int hoursAgo) {
        return reservations.save(new Reservation(item, member, NOW.minus(Duration.ofHours(hoursAgo))));
    }

    private Reservation reload(Reservation reservation) {
        return reservations.findById(reservation.getId()).orElseThrow();
    }

    @Test
    void anAvailableCopyIsWithdrawnAndTheReasonAndTimeAreStored() {
        copies.save(new Copy(item, "WD-1001"));

        WithdrawalReceipt receipt = service.withdraw("WD-1001", WithdrawalReason.DAMAGED);

        Copy stored = copies.findWithItemByBarcode("WD-1001").orElseThrow();
        assertThat(stored.getState()).isEqualTo(CopyState.WITHDRAWN);
        assertThat(stored.getWithdrawalReason()).isEqualTo(WithdrawalReason.DAMAGED);
        assertThat(stored.getWithdrawnAt()).isEqualTo(NOW);
        assertThat(receipt).isEqualTo(
                new WithdrawalReceipt("Synthetic Withdrawn Title", "WD-1001", WithdrawalReason.DAMAGED, 0));
    }

    @Test
    void withdrawingALoanedCopyIsRefusedAndNothingChanges() {
        onLoan("WD-1002");

        assertThatThrownBy(() -> service.withdraw("WD-1002", WithdrawalReason.LOST))
                .isInstanceOf(WithdrawalNotAllowedException.class)
                .hasMessage("This copy is on loan and cannot be withdrawn. Record its return first.");

        Copy stored = copies.findWithItemByBarcode("WD-1002").orElseThrow();
        assertThat(stored.getState()).isEqualTo(CopyState.LOANED);
        assertThat(stored.getWithdrawalReason()).isNull();
    }

    @Test
    void anUnknownBarcodeIsRefusedInPlainLanguage() {
        assertThatThrownBy(() -> service.withdraw("WD-9999", WithdrawalReason.LOST))
                .isInstanceOf(UnknownRecordException.class)
                .hasMessage("No copy with barcode WD-9999.");
    }

    @Test
    void withdrawingTheLastCopyInCirculationCancelsTheWaitingReservationsWithTheReasonTitleWithdrawn() {
        copies.save(new Copy(item, "WD-1003"));
        Copy gone = copies.save(new Copy(item, "WD-1004"));
        gone.withdraw(WithdrawalReason.LOST, NOW.minus(Duration.ofDays(30)));
        copies.save(gone);
        Reservation first = waiting(waiter, 5);
        Reservation second = waiting(student, 3);

        WithdrawalReceipt receipt = service.withdraw("WD-1003", WithdrawalReason.OUTDATED);

        assertThat(receipt.cancelledReservations()).isEqualTo(2);
        assertThat(reload(first).getStatus()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(reload(first).getCancelReason()).isEqualTo("title withdrawn");
        assertThat(reload(second).getStatus()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(reload(second).getCancelReason()).isEqualTo("title withdrawn");
    }

    @Test
    void withdrawingACopyWhileAnotherIsStillInCirculationLeavesTheWaitingReservationsAlone() {
        copies.save(new Copy(item, "WD-1005"));
        onLoan("WD-1006");
        Reservation queued = waiting(waiter, 5);

        WithdrawalReceipt receipt = service.withdraw("WD-1005", WithdrawalReason.DAMAGED);

        assertThat(receipt.cancelledReservations()).isZero();
        assertThat(reload(queued).getStatus()).isEqualTo(ReservationStatus.WAITING);
        assertThat(reload(queued).getCancelReason()).isNull();
    }
}

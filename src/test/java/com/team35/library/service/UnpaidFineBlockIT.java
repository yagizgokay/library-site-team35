package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.MemberNotEligibleException;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationStatus;
import com.team35.library.domain.Role;
import com.team35.library.domain.WithdrawalReason;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.FineRepository;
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

/**
 * LIB-64: a member whose unpaid fines are above the blocking threshold cannot borrow or reserve (BR-05, SR-04, S1-Q11).
 * The shipped threshold is 0 TL, so any unpaid fine blocks (OQ-05).
 */
@SpringBootTest
class UnpaidFineBlockIT {

    // Monday 2026-12-07, 10:30 in Istanbul.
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
    private FineRepository fines;

    @Autowired
    private ReservationRepository reservations;

    @Autowired
    private LoanPeriodPolicy policy;

    private Item item;
    private Member fined;

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000000064", "Synthetic Fine Title", "Test Author"));
        copies.save(new Copy(item, "BC-6401"));
        fined = members.save(new Member("fined.student", "Synthetic Fined Student", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        fines.deleteAll();
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    /** Lends a new copy of the title to the member the given number of days before now (14-day loan). */
    private Copy lentDaysAgo(Member member, String barcode, int days) {
        Copy copy = copies.save(new Copy(item, barcode));
        loans.save(copy.lendTo(member, NOW.minus(Duration.ofDays(days)), policy));
        return copies.save(copy);
    }

    /** A copy lent 18 days ago and returned now: four days late, so a 30 TL unpaid fine (BR-11, as in OverdueFineIT). */
    private void thirtyTlUnpaidFine(Member member, String barcode) {
        lentDaysAgo(member, barcode, 18);
        loanService.returnCopy(barcode);
    }

    /** Takes the fined copy out of circulation, so that the title's only other copy decides availability. */
    private void withdraw(String barcode) {
        Copy copy = copies.findWithItemByBarcode(barcode).orElseThrow();
        copy.withdraw(WithdrawalReason.LOST, NOW);
        copies.save(copy);
    }

    @Test
    void aMemberWithAnUnpaidFineCannotBorrowAndNothingChanges() {
        thirtyTlUnpaidFine(fined, "BC-6402");
        long loansBefore = loans.count();

        assertThatThrownBy(() -> loanService.lend("BC-6401", "fined.student"))
                .isInstanceOf(MemberNotEligibleException.class)
                .hasMessage("fined.student cannot borrow: 30.00 TL unpaid fines.");

        assertThat(loans.count()).isEqualTo(loansBefore);
        assertThat(copies.findWithItemByBarcode("BC-6401").orElseThrow().getState()).isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void aMemberWithAnOverdueLoanAndAnUnpaidFineIsToldBothInOneMessage() {
        // The wording the client gave in session 1 (S1-Q29) and FS-01: one refusal naming both reasons.
        thirtyTlUnpaidFine(fined, "BC-6402");
        lentDaysAgo(fined, "BC-6403", 20);

        assertThatThrownBy(() -> loanService.lend("BC-6401", "fined.student"))
                .isInstanceOf(MemberNotEligibleException.class)
                .hasMessage("fined.student cannot borrow: 1 overdue item(s) and 30.00 TL unpaid fines.");
    }

    @Test
    void theDeskPreviewGivesTheSameRefusalBeforeConfirmation() {
        thirtyTlUnpaidFine(fined, "BC-6402");

        LoanPreview preview = loanService.preview("BC-6401", "fined.student");

        assertThat(preview.unpaidFines()).isEqualByComparingTo("30");
        assertThat(preview.refusal()).isEqualTo("fined.student cannot borrow: 30.00 TL unpaid fines.");
    }

    @Test
    void aMemberWithAnUnpaidFineCannotReserveAndNothingChanges() {
        thirtyTlUnpaidFine(fined, "BC-6402");
        // Every copy of the title is on loan to someone else, so the title could otherwise be reserved (BR-12).
        members.save(new Member("other.student", "Other Student", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
        loanService.lend("BC-6401", "other.student");
        withdraw("BC-6402");

        assertThatThrownBy(() -> reservationService.reserve("9780000000064", "fined.student"))
                .isInstanceOf(MemberNotEligibleException.class)
                .hasMessage("Member fined.student cannot reserve: has unpaid fines");

        assertThat(reservations.count()).isZero();
    }

    @Test
    void aMemberWithAnUnpaidFineCanStillReturnACopy() {
        thirtyTlUnpaidFine(fined, "BC-6402");
        lentDaysAgo(fined, "BC-6403", 2);

        assertThatCode(() -> loanService.returnCopy("BC-6403")).doesNotThrowAnyException();

        assertThat(loans.findAll()).allMatch(loan -> loan.getStatus() == LoanStatus.RETURNED);
    }

    @Test
    void aWaiterWithAnUnpaidFineIsSkippedAndKeepsTheirPlace() {
        members.save(new Member("other.student", "Other Student", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
        loanService.lend("BC-6401", "other.student");
        thirtyTlUnpaidFine(fined, "BC-6402");
        withdraw("BC-6402");
        Member second = members.save(new Member("second.waiter", "Second Waiter", MemberCategory.GRADUATE,
                Role.MEMBER));
        Reservation first = reservations.save(new Reservation(item, fined, NOW.minus(Duration.ofHours(48))));
        Reservation next = reservations.save(new Reservation(item, second, NOW.minus(Duration.ofHours(24))));

        loanService.returnCopy("BC-6401");

        assertThat(reservations.findById(next.getId()).orElseThrow().getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(reservations.findById(first.getId()).orElseThrow().getStatus())
                .as("the fined member is skipped but keeps their place (BR-09)")
                .isEqualTo(ReservationStatus.WAITING);
    }
}

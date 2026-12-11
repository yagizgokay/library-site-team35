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
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.FineRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import com.team35.library.repo.ReservationRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** LIB-39: what the desk page shows before a loan (FS-01 preview) and after a return (FS-02 outputs). */
@SpringBootTest
class DeskOperationsIT {

    // Monday 2026-12-07, 10:30 in Istanbul; an undergraduate loan made now is due Monday 2026-12-21.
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
    private Member student;

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000000039", "Synthetic Desk Title", "Test Author"));
        copies.save(new Copy(item, "BC-3901"));
        student = members.save(new Member("desk.student", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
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

    /** Lends a new copy to the student the given number of days before now (14-day loan). */
    private void lentDaysAgo(String barcode, int days) {
        Copy copy = copies.save(new Copy(item, barcode));
        loans.save(copy.lendTo(student, NOW.minus(Duration.ofDays(days)), policy));
        copies.save(copy);
    }

    @Test
    void thePreviewShowsTheMemberTheirLoansAndFinesTheTitleAndTheDueDateAndChangesNothing() {
        // One copy returned four days late (30 TL unpaid fine, as in OverdueFineIT) and one copy still on loan.
        // Since LIB-64 the unpaid fine also blocks the loan (BR-05), so the preview carries that refusal too.
        lentDaysAgo("BC-3902", 18);
        loanService.returnCopy("BC-3902");
        lentDaysAgo("BC-3903", 2);
        long loansBefore = loans.count();

        LoanPreview preview = loanService.preview("BC-3901", "desk.student");

        assertThat(preview)
                .usingRecursiveComparison()
                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .isEqualTo(new LoanPreview("Synthetic Student", MemberCategory.UNDERGRADUATE, 1, 3,
                        new BigDecimal("30"), "Synthetic Desk Title", "BC-3901", CopyState.AVAILABLE,
                        LocalDate.of(2026, 12, 21), "desk.student cannot borrow: 30.00 TL unpaid fines."));
        assertThat(loans.count()).isEqualTo(loansBefore);
        assertThat(copies.findWithItemByBarcode("BC-3901").orElseThrow().getState()).isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void thePreviewOfACopyOnLoanGivesTheRefusalBeforeConfirmationAndChangesNothing() {
        Member other = members.save(new Member("other.student", "Other Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        loanService.lend("BC-3901", other.getUsername());

        LoanPreview preview = loanService.preview("BC-3901", "desk.student");

        assertThat(preview).as("the preview is still shown").isNotNull();
        assertThat(preview.refusal()).isEqualTo("This copy is on loan, due back on 2026-12-21.");
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void thePreviewForAMemberWithAnOverdueLoanGivesTheRefusalBeforeConfirmation() {
        lentDaysAgo("BC-3906", 20);

        LoanPreview preview = loanService.preview("BC-3901", "desk.student");

        assertThat(preview.refusal()).isEqualTo("desk.student cannot borrow: 1 overdue item(s).");
        assertThat(copies.findWithItemByBarcode("BC-3901").orElseThrow().getState()).isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void thePreviewOfAnUnknownBarcodeOrUsernameIsRefusedWithAPlainMessage() {
        assertThatThrownBy(() -> loanService.preview("BC-9999", "desk.student"))
                .isInstanceOf(UnknownRecordException.class)
                .hasMessage("No copy with barcode BC-9999.");
        assertThatThrownBy(() -> loanService.preview("BC-3901", "no.such.member"))
                .isInstanceOf(UnknownRecordException.class)
                .hasMessage("No member with username no.such.member.");
    }

    @Test
    void aLateReturnWithNobodyWaitingGivesTheFineAndSendsTheCopyToTheOpenShelf() {
        lentDaysAgo("BC-3904", 18);

        ReturnReceipt receipt = loanService.recordReturn("BC-3904");

        assertThat(receipt)
                .usingRecursiveComparison()
                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .isEqualTo(new ReturnReceipt("Synthetic Desk Title", "BC-3904", new BigDecimal("30"), null, null));
    }

    @Test
    void aReturnWithAnEligibleWaiterNamesTheMemberAndTheHoldDateForTheHoldShelf() {
        lentDaysAgo("BC-3905", 3);
        Member waiter = members.save(new Member("desk.waiter", "Waiting Member", MemberCategory.GRADUATE, Role.MEMBER));
        reservations.save(new Reservation(item, waiter, NOW.minus(Duration.ofDays(1))));

        ReturnReceipt receipt = loanService.recordReturn("BC-3905");

        // Held for three days from Monday 2026-12-07 10:30, so until Thursday 2026-12-10 10:30 (BR-14, SR-08).
        assertThat(receipt)
                .usingRecursiveComparison()
                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .isEqualTo(new ReturnReceipt("Synthetic Desk Title", "BC-3905", BigDecimal.ZERO,
                        "Waiting Member", LocalDateTime.of(2026, 12, 10, 10, 30)));
    }
}

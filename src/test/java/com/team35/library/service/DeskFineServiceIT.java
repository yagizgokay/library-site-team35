package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Fine;
import com.team35.library.domain.FineClearingNotAllowedException;
import com.team35.library.domain.Item;
import com.team35.library.domain.Loan;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.FineRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import java.math.BigDecimal;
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

/** LIB-74: what the desk shows before a librarian clears a fine (UR-07, SR-18; refusal wording OQ-14). */
@SpringBootTest
class DeskFineServiceIT {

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
    private DeskFineService deskFines;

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
    private LoanPeriodPolicy policy;

    private Item item;
    private Member student;
    private Member librarian;

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000007401", "Synthetic Desk Fines", "Test Author"));
        student = members.save(new Member("deskfine.student", "Desk Fine Student", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
        librarian = members.save(new Member("deskfine.librarian", "Desk Fine Librarian", MemberCategory.ADMINISTRATIVE,
                Role.LIBRARIAN));
    }

    @AfterEach
    void cleanUp() {
        fines.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    /** Lends a new copy the given number of days before now (due 14 days later), returns it now and records the fine. */
    private Fine lateReturn(String barcode, int daysAgo, String amount) {
        Copy copy = copies.save(new Copy(item, barcode));
        Loan loan = loans.save(copy.lendTo(student, NOW.minus(Duration.ofDays(daysAgo)), policy));
        copies.save(copy);
        loan.returnCopy(NOW);
        loans.save(loan);
        return fines.save(new Fine(loan, new BigDecimal(amount), NOW));
    }

    @Test
    void theDeskListsTheMembersUnpaidFinesWithTheirIdsNameAndTotalButNotClearedOnes() {
        // Lent 2026-11-18, due 2026-12-02, returned today: 6 days late.
        Fine first = lateReturn("DF-0001", 20, "20.00");
        // Lent 2026-11-20, due 2026-12-04, returned today: 4 days late.
        Fine second = lateReturn("DF-0002", 18, "30.00");
        Fine cleared = lateReturn("DF-0003", 19, "50.00");
        cleared.clear(librarian, NOW);
        fines.save(cleared);

        DeskFines result = deskFines.finesAtDesk("deskfine.student");

        assertThat(result.username()).isEqualTo("deskfine.student");
        assertThat(result.fullName()).isEqualTo("Desk Fine Student");
        assertThat(result.unpaid().fines())
                .extracting(MemberFine::fineId, MemberFine::barcode, MemberFine::daysLate)
                .containsExactly(tuple(first.getId(), "DF-0001", 6L), tuple(second.getId(), "DF-0002", 4L));
        assertThat(result.unpaid().total()).isEqualByComparingTo("50.00");
    }

    @Test
    void anUnknownUsernameAtTheDeskIsRefusedInPlainLanguage() {
        assertThatThrownBy(() -> deskFines.finesAtDesk("nobody.here"))
                .isInstanceOf(UnknownRecordException.class)
                .hasMessage("No member with username nobody.here.");
    }

    @Test
    void theFineToClearShowsTheMemberTitleBarcodeDaysLateAndAmount() {
        Fine fine = lateReturn("DF-0011", 20, "20.00");

        FineToClear result = deskFines.fineToClear(fine.getId());

        assertThat(result.fineId()).isEqualTo(fine.getId());
        assertThat(result.username()).isEqualTo("deskfine.student");
        assertThat(result.fullName()).isEqualTo("Desk Fine Student");
        assertThat(result.title()).isEqualTo("Synthetic Desk Fines");
        assertThat(result.barcode()).isEqualTo("DF-0011");
        assertThat(result.daysLate()).isEqualTo(6L);
        assertThat(result.amount()).isEqualByComparingTo("20.00");
    }

    @Test
    void anUnknownFineIsRefusedBeforeConfirmation() {
        assertThatThrownBy(() -> deskFines.fineToClear(-1L))
                .isInstanceOf(UnknownRecordException.class)
                .hasMessage("No fine with id -1.");
    }

    @Test
    void anAlreadyClearedFineIsRefusedBeforeConfirmation() {
        Fine fine = lateReturn("DF-0021", 20, "20.00");
        fine.clear(librarian, NOW);
        fines.save(fine);

        assertThatThrownBy(() -> deskFines.fineToClear(fine.getId()))
                .isInstanceOf(FineClearingNotAllowedException.class)
                .hasMessage("This fine is already cleared.");
    }
}

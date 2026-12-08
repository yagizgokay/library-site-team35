package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Fine;
import com.team35.library.domain.FineClearingNotAllowedException;
import com.team35.library.domain.FineStatus;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.MemberNotEligibleException;
import com.team35.library.domain.Role;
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
 * LIB-63: a librarian clears a fine after the member has paid at the desk (UR-07, UR-08, SR-18, S1-Q11). Payment is
 * physical; the system records only when and by whom the fine was cleared. Clearing the last unpaid fine lifts the
 * block of BR-05 (moved here from LIB-64).
 */
@SpringBootTest
class FineClearingIT {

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
    private FineClearingService clearing;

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
    private Member fined;
    private Member librarian;

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000000063", "Synthetic Clearing Title", "Test Author"));
        copies.save(new Copy(item, "BC-6301"));
        fined = members.save(new Member("fined.student", "Synthetic Fined Student", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
        librarian = members.save(new Member("desk.librarian", "Synthetic Desk Librarian",
                MemberCategory.ADMINISTRATIVE, Role.LIBRARIAN));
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

    /**
     * A copy lent to the member 18 days ago and returned now: four days late, so a 30 TL unpaid fine (BR-11, as in
     * OverdueFineIT). Returns the id of that fine.
     */
    private long thirtyTlUnpaidFine(String barcode) {
        Copy copy = copies.save(new Copy(item, barcode));
        loans.save(copy.lendTo(fined, NOW.minus(Duration.ofDays(18)), policy));
        copies.save(copy);
        loanService.returnCopy(barcode);
        return fines.findAll().stream().mapToLong(Fine::getId).max().orElseThrow();
    }

    private Fine reload(long fineId) {
        return fines.findById(fineId).orElseThrow();
    }

    /** Id of the librarian who cleared the fine, or {@code null}; the proxy gives its id without loading it. */
    private Long clearedById(long fineId) {
        Member by = reload(fineId).getClearedBy();
        return by == null ? null : by.getId();
    }

    @Test
    void aLibrarianClearsAnUnpaidFineAndTheFineKeepsWhenAndByWhom() {
        long fineId = thirtyTlUnpaidFine("BC-6302");

        clearing.clear(fineId, "desk.librarian");

        Fine fine = reload(fineId);
        assertThat(fine.getStatus()).isEqualTo(FineStatus.CLEARED);
        assertThat(fine.getClearedAt()).isEqualTo(NOW);
        assertThat(clearedById(fineId)).isEqualTo(librarian.getId());
    }

    @Test
    void aMemberCannotClearAFineAndNothingChanges() {
        long fineId = thirtyTlUnpaidFine("BC-6303");

        assertThatThrownBy(() -> clearing.clear(fineId, "fined.student"))
                .isInstanceOf(FineClearingNotAllowedException.class)
                .hasMessage("Only a librarian can clear a fine.");

        Fine fine = reload(fineId);
        assertThat(fine.getStatus()).isEqualTo(FineStatus.UNPAID);
        assertThat(fine.getClearedAt()).isNull();
        assertThat(clearedById(fineId)).isNull();
    }

    @Test
    void aClearedFineCannotBeClearedAgainAndNothingChanges() {
        long fineId = thirtyTlUnpaidFine("BC-6304");
        members.save(new Member("second.librarian", "Synthetic Second Librarian", MemberCategory.ADMINISTRATIVE,
                Role.LIBRARIAN));
        clearing.clear(fineId, "desk.librarian");

        assertThatThrownBy(() -> clearing.clear(fineId, "second.librarian"))
                .isInstanceOf(FineClearingNotAllowedException.class)
                .hasMessage("This fine is already cleared.");

        Fine fine = reload(fineId);
        assertThat(fine.getStatus()).isEqualTo(FineStatus.CLEARED);
        assertThat(fine.getClearedAt()).isEqualTo(NOW);
        assertThat(clearedById(fineId)).as("still the first librarian").isEqualTo(librarian.getId());
    }

    @Test
    void clearingTheLastUnpaidFineLetsTheMemberBorrowAgain() {
        long first = thirtyTlUnpaidFine("BC-6305");
        long second = thirtyTlUnpaidFine("BC-6306");

        clearing.clear(first, "desk.librarian");

        assertThatThrownBy(() -> loanService.lend("BC-6301", "fined.student"))
                .as("one unpaid fine is still left")
                .isInstanceOf(MemberNotEligibleException.class)
                .hasMessage("fined.student cannot borrow: 30.00 TL unpaid fines.");

        clearing.clear(second, "desk.librarian");
        loanService.lend("BC-6301", "fined.student");

        assertThat(loans.findAll()).filteredOn(l -> l.getStatus() == LoanStatus.ACTIVE).hasSize(1);
    }

    @Test
    void anUnknownFineIsRefused() {
        assertThatThrownBy(() -> clearing.clear(999_999L, "desk.librarian"))
                .isInstanceOf(UnknownRecordException.class)
                .hasMessage("No fine with id 999999.");
    }
}

package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Fine;
import com.team35.library.domain.FineStatus;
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

/** LIB-61: returning an overdue copy records an UNPAID fine for that loan (S1-Q11, BR-11, SR-18). */
@SpringBootTest
class OverdueFineIT {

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

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000000061", "Synthetic Title", "Test Author"));
        student = members.save(new Member("late.student", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        fines.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    /** Lends a new copy to the student the given number of days before now (14-day loan, S1-Q10). */
    private Loan lentDaysAgo(String barcode, int days) {
        Copy copy = copies.save(new Copy(item, barcode));
        Loan loan = loans.save(copy.lendTo(student, NOW.minus(Duration.ofDays(days)), policy));
        copies.save(copy);
        return loan;
    }

    @Test
    void anUndergraduateReturningFourDaysLateGetsAnUnpaidFineOfThirtyTl() {
        // Lent Thursday 2026-11-19, due at the end of Thursday 2026-12-03; returned Monday 2026-12-07: 4 days late.
        Loan loan = lentDaysAgo("BC-0611", 18);

        loanService.returnCopy("BC-0611");

        Fine fine = fines.findByLoan(loan).orElse(null);
        assertThat(fine).as("an overdue return must record a fine").isNotNull();
        assertThat(fine.getAmount()).isEqualByComparingTo("30");
        assertThat(fine.getStatus()).isEqualTo(FineStatus.UNPAID);
        assertThat(fine.getMember().getId()).isEqualTo(student.getId());
        assertThat(fine.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void aCopyReturnedBeforeItsDueDateRecordsNoFine() {
        Loan loan = lentDaysAgo("BC-0612", 3);

        loanService.returnCopy("BC-0612");

        assertThat(fines.findByLoan(loan)).isEmpty();
    }
}

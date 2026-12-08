package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.team35.library.domain.Copy;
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
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** LIB-32: a member's own current loans with due dates (UR-05, SR-13). */
@SpringBootTest
class MemberLoanServiceIT {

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
    private MemberLoanService memberLoans;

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

    private Item software;
    private Item databases;
    private Member student;
    private Member other;

    @BeforeEach
    void seed() {
        software = items.save(new Item("9780000003201", "Synthetic Software Engineering", "Test Author"));
        databases = items.save(new Item("9780000003202", "Synthetic Database Systems", "Test Author"));
        student = members.save(new Member("my.student", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        other = members.save(new Member("my.other", "Synthetic Other", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        fines.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    /** Lends a new copy of the item to the member the given number of days before now (14-day loan, S1-Q10). */
    private Loan lend(Item item, String barcode, Member member, int daysAgo) {
        Copy copy = copies.save(new Copy(item, barcode));
        Loan loan = loans.save(copy.lendTo(member, NOW.minus(Duration.ofDays(daysAgo)), policy));
        copies.save(copy);
        return loan;
    }

    @Test
    void theMemberSeesExactlyTheirActiveLoansWithTitleBarcodeAndDueDateSoonestFirst() {
        // Lent Monday 2026-12-07, due Monday 2026-12-21.
        lend(software, "MY-0001", student, 1);
        // Lent Saturday 2026-12-05, due Saturday 2026-12-19.
        lend(databases, "MY-0002", student, 3);
        // Returned: no longer a current loan.
        Loan returned = lend(software, "MY-0003", student, 2);
        returned.returnCopy(NOW.minus(Duration.ofHours(1)));
        loans.save(returned);
        // Another member's loan is never listed.
        lend(databases, "MY-0004", other, 1);

        assertThat(memberLoans.currentLoansOf("my.student"))
                .extracting(MemberLoan::title, MemberLoan::barcode, MemberLoan::dueDate)
                .containsExactly(
                        tuple("Synthetic Database Systems", "MY-0002", LocalDate.of(2026, 12, 19)),
                        tuple("Synthetic Software Engineering", "MY-0001", LocalDate.of(2026, 12, 21)));
    }

    @Test
    void aLoanPastTheEndOfItsDueDayIsMarkedOverdueAndALoanDueTodayIsNot() {
        // Lent Wednesday 2026-11-18, due at the end of Wednesday 2026-12-02: overdue now.
        lend(software, "MY-0011", student, 20);
        // Lent Tuesday 2026-11-24, due at the end of today, Tuesday 2026-12-08: not yet overdue (OQ-07).
        lend(databases, "MY-0012", student, 14);
        // Lent Monday 2026-12-07, due Monday 2026-12-21.
        lend(software, "MY-0013", student, 1);

        assertThat(memberLoans.currentLoansOf("my.student"))
                .extracting(MemberLoan::barcode, MemberLoan::dueDate, MemberLoan::overdue)
                .containsExactly(
                        tuple("MY-0011", LocalDate.of(2026, 12, 2), true),
                        tuple("MY-0012", LocalDate.of(2026, 12, 8), false),
                        tuple("MY-0013", LocalDate.of(2026, 12, 21), false));
    }
}

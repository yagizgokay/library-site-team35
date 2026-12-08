package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Fine;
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

/** LIB-62: a member's own unpaid fines with title, days late, amount and total (UR-07, SR-13, SR-18). */
@SpringBootTest
class MemberFineServiceIT {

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
    private MemberFineService memberFines;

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
        software = items.save(new Item("9780000006201", "Synthetic Fine Engineering", "Test Author"));
        databases = items.save(new Item("9780000006202", "Synthetic Late Databases", "Test Author"));
        student = members.save(new Member("fine.student", "Fine Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        other = members.save(new Member("fine.other", "Fine Other", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        fines.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    /** Lends a new copy the given number of days before now (due 14 days later), returns it at {@code returnedAt} and records the fine. */
    private void lateReturn(Item item, String barcode, Member member, int daysAgo, Instant returnedAt, String amount) {
        Copy copy = copies.save(new Copy(item, barcode));
        Loan loan = loans.save(copy.lendTo(member, NOW.minus(Duration.ofDays(daysAgo)), policy));
        copies.save(copy);
        loan.returnCopy(returnedAt);
        loans.save(loan);
        fines.save(new Fine(loan, new BigDecimal(amount), returnedAt));
    }

    @Test
    void theMemberSeesTheirUnpaidFinesOldestFirstWithDaysLateAmountAndTotal() {
        // Lent Wednesday 2026-11-18, due Wednesday 2026-12-02, returned Saturday 2026-12-05: 3 days late.
        lateReturn(software, "FN-0001", student, 20, Instant.parse("2026-12-05T09:00:00Z"), "20.00");
        // Lent Friday 2026-11-20, due Friday 2026-12-04, returned today, Tuesday 2026-12-08: 4 days late.
        lateReturn(databases, "FN-0002", student, 18, NOW, "30.00");
        // Another member's fine is never listed or counted.
        lateReturn(databases, "FN-0003", other, 20, NOW, "50.00");

        MemberFines result = memberFines.unpaidFinesOf("fine.student");

        assertThat(result.fines())
                .extracting(MemberFine::title, MemberFine::barcode, MemberFine::daysLate)
                .containsExactly(
                        tuple("Synthetic Fine Engineering", "FN-0001", 3L),
                        tuple("Synthetic Late Databases", "FN-0002", 4L));
        assertThat(result.fines()).extracting(MemberFine::amount)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("20.00"), new BigDecimal("30.00"));
        assertThat(result.total()).isEqualByComparingTo("50.00");
    }

    @Test
    void aMemberWithoutFinesOwesNothing() {
        lateReturn(databases, "FN-0011", other, 20, NOW, "50.00");

        MemberFines result = memberFines.unpaidFinesOf("fine.student");

        assertThat(result.fines()).isEmpty();
        assertThat(result.total()).isEqualByComparingTo("0");
    }
}

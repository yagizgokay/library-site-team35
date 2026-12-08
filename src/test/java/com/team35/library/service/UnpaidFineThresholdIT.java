package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.team35.library.domain.Copy;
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
import org.springframework.test.context.TestPropertySource;

/**
 * LIB-64: the blocking threshold is a configuration value (BR-20, SR-17). Only unpaid fines above it block a loan
 * (BR-05); here it is set to 50 TL instead of the shipped 0 TL.
 */
@SpringBootTest
@TestPropertySource(properties = "library.unpaid-fine-blocking-threshold=50")
class UnpaidFineThresholdIT {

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
        item = items.save(new Item("9780000000065", "Synthetic Threshold Title", "Test Author"));
        copies.save(new Copy(item, "BC-6501"));
        student = members.save(new Member("threshold.student", "Synthetic Student", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        fines.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    /**
     * Lends a copy the given number of days ago and returns it now. A 14-day undergraduate loan with one grace day
     * at 10 TL a day: 20 days ago gives 6 days late and 50 TL, 21 days ago gives 7 days late and 60 TL (BR-11).
     */
    private void returnedLate(String barcode, int daysAgo) {
        Copy copy = copies.save(new Copy(item, barcode));
        loans.save(copy.lendTo(student, NOW.minus(Duration.ofDays(daysAgo)), policy));
        copies.save(copy);
        loanService.returnCopy(barcode);
    }

    @Test
    void unpaidFinesEqualToTheThresholdDoNotBlock() {
        returnedLate("BC-6502", 20);

        loanService.lend("BC-6501", "threshold.student");

        assertThat(loans.findAll()).anyMatch(loan -> loan.getStatus() == LoanStatus.ACTIVE);
    }

    @Test
    void unpaidFinesAboveTheThresholdBlock() {
        returnedLate("BC-6502", 21);

        assertThatThrownBy(() -> loanService.lend("BC-6501", "threshold.student"))
                .isInstanceOf(MemberNotEligibleException.class)
                .hasMessage("threshold.student cannot borrow: 60.00 TL unpaid fines.");
    }
}

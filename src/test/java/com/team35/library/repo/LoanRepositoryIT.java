package com.team35.library.repo;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.Loan;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Role;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Runs against the Flyway schema (V1, V2 and V4, ddl-auto=validate). */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class LoanRepositoryIT {

    private static final Instant LOANED_AT = Instant.parse("2026-12-07T07:30:00Z");

    private final LoanPeriodPolicy policy = new LoanPeriodPolicy(Map.of(
            MemberCategory.UNDERGRADUATE, 14,
            MemberCategory.GRADUATE, 14,
            MemberCategory.ACADEMIC, 30,
            MemberCategory.ADMINISTRATIVE, 14), ZoneId.of("Europe/Istanbul"), Set.of());

    @Autowired
    private ItemRepository items;

    @Autowired
    private CopyRepository copies;

    @Autowired
    private MemberRepository members;

    @Autowired
    private LoanRepository loans;

    @AfterEach
    void cleanUp() {
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    @Test
    void loanIsStoredWithItsCopyMemberAndDates() {
        Item item = items.save(new Item("9780000000001", "Synthetic Title", "Test Author"));
        Copy copy = copies.save(new Copy(item, "BC-0001"));
        Member member = members.save(
                new Member("ug.student1", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));

        Loan saved = loans.save(copy.lendTo(member, LOANED_AT, policy));
        copies.save(copy);

        Loan found = loans.findWithCopyAndMemberById(saved.getId()).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(LoanStatus.ACTIVE);
        assertThat(found.getCopy().getBarcode()).isEqualTo("BC-0001");
        assertThat(found.getMember().getUsername()).isEqualTo("ug.student1");
        assertThat(found.getLoanedAt()).isEqualTo(LOANED_AT);
        assertThat(found.getDueAt()).isEqualTo(Instant.parse("2026-12-21T20:59:59Z"));
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState())
                .isEqualTo(CopyState.LOANED);
    }

    @Test
    void returnedLoanIsStoredWithItsMomentOfReturnAndTheCopyIsAvailable() {
        Item item = items.save(new Item("9780000000001", "Synthetic Title", "Test Author"));
        Copy copy = copies.save(new Copy(item, "BC-0001"));
        Member member = members.save(
                new Member("ug.student1", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        Loan loan = loans.save(copy.lendTo(member, LOANED_AT, policy));
        Instant returnedAt = Instant.parse("2026-12-10T12:00:00Z");

        loan.returnCopy(returnedAt);
        loans.save(loan);
        copies.save(copy);

        Loan found = loans.findWithCopyAndMemberById(loan.getId()).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(LoanStatus.RETURNED);
        assertThat(found.getReturnedAt()).isEqualTo(returnedAt);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState())
                .isEqualTo(CopyState.AVAILABLE);
    }
}

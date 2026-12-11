package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyNotAvailableException;
import com.team35.library.domain.CopyNotOnLoanException;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.Loan;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.MemberNotEligibleException;
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/** LIB-29, LIB-33: lending and returning through the service, with the real schema and a fixed clock. */
@SpringBootTest
class LoanServiceIT {

    // Monday 2026-12-07, 10:30 in Istanbul; an undergraduate loan is due Monday 2026-12-21.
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
    private LoanService service;

    @Autowired
    private ItemRepository items;

    @Autowired
    private CopyRepository copies;

    @Autowired
    private MemberRepository members;

    @Autowired
    private LoanRepository loans;

    @Autowired
    private LoanPeriodPolicy policy;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void seed() {
        Item item = items.save(new Item("9780000000001", "Synthetic Title", "Test Author"));
        copies.save(new Copy(item, "BC-0001"));
        members.save(new Member("ug.student1", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    @Test
    void lendingStoresAnActiveLoanDatedByTheClockAndMarksTheCopyLoaned() {
        Loan loan = service.lend("BC-0001", "ug.student1");

        assertThat(loan).as("the service returns the new loan").isNotNull();
        Loan stored = loans.findWithCopyAndMemberById(loan.getId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(LoanStatus.ACTIVE);
        assertThat(stored.getCopy().getBarcode()).isEqualTo("BC-0001");
        assertThat(stored.getMember().getUsername()).isEqualTo("ug.student1");
        assertThat(stored.getLoanedAt()).isEqualTo(NOW);
        assertThat(stored.getDueAt()).isEqualTo(Instant.parse("2026-12-21T20:59:59Z"));
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState())
                .isEqualTo(CopyState.LOANED);
    }

    @Test
    void lendingALoanedCopyIsRefusedWithItsDueDateAndChangesNothing() {
        members.save(new Member("ug.student2", "Second Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        service.lend("BC-0001", "ug.student1");

        assertThatThrownBy(() -> service.lend("BC-0001", "ug.student2"))
                .isInstanceOf(CopyNotAvailableException.class)
                .hasMessage("This copy is on loan, due back on 2026-12-21.");

        assertThat(loans.count()).isEqualTo(1);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState())
                .isEqualTo(CopyState.LOANED);
    }

    @Test
    void memberWithAnOverdueLoanCannotBorrowAndNothingChanges() {
        // A second copy lent 20 days ago to the same undergraduate: due 6 days ago, still not returned.
        Copy older = copies.save(new Copy(items.findAll().get(0), "BC-0002"));
        Member member = members.findByUsername("ug.student1").orElseThrow();
        loans.save(older.lendTo(member, NOW.minus(Duration.ofDays(20)), policy));
        copies.save(older);

        assertThatThrownBy(() -> service.lend("BC-0001", "ug.student1"))
                .isInstanceOf(MemberNotEligibleException.class)
                .hasMessage("ug.student1 cannot borrow: 1 overdue item(s).");

        assertThat(loans.count()).isEqualTo(1);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState())
                .isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void lendingAWithdrawnCopyIsRefusedAndChangesNothing() {
        // There is no withdraw operation yet (LIB-40), so the copy is marked withdrawn directly in the database.
        jdbc.update("UPDATE copies SET state = 'WITHDRAWN' WHERE barcode = 'BC-0001'");

        assertThatThrownBy(() -> service.lend("BC-0001", "ug.student1"))
                .isInstanceOf(CopyNotAvailableException.class)
                .extracting(refused -> ((CopyNotAvailableException) refused).getState())
                .isEqualTo(CopyState.WITHDRAWN);

        assertThat(loans.count()).isZero();
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState())
                .isEqualTo(CopyState.WITHDRAWN);
    }

    // LIB-67, OQ-09 working assumption (team decision 2026-12-11): a plain message instead of the state's enum name.
    @Test
    void lendingAWithdrawnCopyIsRefusedWithAPlainMessage() {
        jdbc.update("UPDATE copies SET state = 'WITHDRAWN' WHERE barcode = 'BC-0001'");

        assertThatThrownBy(() -> service.lend("BC-0001", "ug.student1"))
                .isInstanceOf(CopyNotAvailableException.class)
                .hasMessage("This copy has been withdrawn from circulation and cannot be lent.");

        assertThat(loans.count()).isZero();
    }

    // LIB-67: the withdrawn check comes with the other copy checks, before the member checks (team assumption).
    @Test
    void aWithdrawnCopyIsReportedBeforeTheMembersOverdueLoan() {
        Copy older = copies.save(new Copy(items.findAll().get(0), "BC-0002"));
        Member member = members.findByUsername("ug.student1").orElseThrow();
        loans.save(older.lendTo(member, NOW.minus(Duration.ofDays(20)), policy));
        copies.save(older);
        jdbc.update("UPDATE copies SET state = 'WITHDRAWN' WHERE barcode = 'BC-0001'");

        assertThatThrownBy(() -> service.lend("BC-0001", "ug.student1"))
                .isInstanceOf(CopyNotAvailableException.class)
                .hasMessage("This copy has been withdrawn from circulation and cannot be lent.");

        assertThat(loans.count()).isEqualTo(1);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState())
                .isEqualTo(CopyState.WITHDRAWN);
    }

    // LIB-67: the preview (FS-01 step 2) reports the same refusal before the loan is confirmed.
    @Test
    void thePreviewOfAWithdrawnCopyShowsThePlainRefusal() {
        jdbc.update("UPDATE copies SET state = 'WITHDRAWN' WHERE barcode = 'BC-0001'");

        assertThat(service.preview("BC-0001", "ug.student1").refusal())
                .isEqualTo("This copy has been withdrawn from circulation and cannot be lent.");
    }

    @Test
    void memberWhoseLoanIsDueTodayIsNotYetOverdue() {
        // Lent 14 days ago at 08:30 in Istanbul, so due today; the clock reads 10:30 on the due day.
        Copy older = copies.save(new Copy(items.findAll().get(0), "BC-0002"));
        Member member = members.findByUsername("ug.student1").orElseThrow();
        loans.save(older.lendTo(member, Instant.parse("2026-11-23T05:30:00Z"), policy));
        copies.save(older);

        assertThatCode(() -> service.lend("BC-0001", "ug.student1"))
                .as("a loan due later today is not overdue yet")
                .doesNotThrowAnyException();
        assertThat(loans.count()).isEqualTo(2);
    }

    /** Gives ug.student1 this many ACTIVE loans on other copies, lent now and not yet due. */
    private void giveActiveLoans(int count) {
        Item item = items.findAll().get(0);
        Member member = members.findByUsername("ug.student1").orElseThrow();
        for (int i = 1; i <= count; i++) {
            Copy other = copies.save(new Copy(item, "BC-01" + i));
            loans.save(other.lendTo(member, NOW, policy));
            copies.save(other);
        }
    }

    @Test
    void memberBelowTheLimitCanBorrow() {
        giveActiveLoans(2);

        assertThatCode(() -> service.lend("BC-0001", "ug.student1"))
                .as("2 active loans is below the limit of 3")
                .doesNotThrowAnyException();
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void memberAtTheLimitIsRefusedAndNothingChanges() {
        giveActiveLoans(3);

        assertThatThrownBy(() -> service.lend("BC-0001", "ug.student1"))
                .isInstanceOf(MemberNotEligibleException.class)
                .hasMessage("ug.student1 already has 3 items on loan (limit 3).");

        assertThat(loans.count()).isEqualTo(3);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState())
                .isEqualTo(CopyState.AVAILABLE);
    }

    /** Gives the member this many ACTIVE loans on new copies, lent now and not yet due. */
    private void giveActiveLoans(Member member, int count) {
        Item item = items.findAll().get(0);
        for (int i = 1; i <= count; i++) {
            Copy other = copies.save(new Copy(item, "BC-" + member.getUsername() + "-" + i));
            loans.save(other.lendTo(member, NOW, policy));
            copies.save(other);
        }
    }

    /** LIB-48 (CR-06, BR-02): each category may borrow up to its own limit; one below is allowed. */
    @ParameterizedTest(name = "{0}: {1} active loans is below the limit {2}")
    @CsvSource({"UNDERGRADUATE, 2, 3", "GRADUATE, 3, 4", "ACADEMIC, 4, 5", "ADMINISTRATIVE, 2, 3"})
    void aMemberOneBelowTheLimitOfTheirCategoryCanBorrow(MemberCategory category, int active, int limit) {
        Member member = members.save(new Member("lim." + category.name().toLowerCase(Locale.ROOT), "Limit Member", category,
                Role.MEMBER));
        giveActiveLoans(member, active);

        assertThatCode(() -> service.lend("BC-0001", member.getUsername())).doesNotThrowAnyException();
        assertThat(loans.countByMemberAndStatus(member, LoanStatus.ACTIVE)).isEqualTo(limit);
    }

    /** LIB-48 (CR-06, BR-02): a member at the limit of their category is refused and nothing changes. */
    @ParameterizedTest(name = "{0}: refused at {1}")
    @CsvSource({"UNDERGRADUATE, 3", "GRADUATE, 4", "ACADEMIC, 5", "ADMINISTRATIVE, 3"})
    void aMemberAtTheLimitOfTheirCategoryIsRefused(MemberCategory category, int limit) {
        Member member = members.save(new Member("lim." + category.name().toLowerCase(Locale.ROOT), "Limit Member", category,
                Role.MEMBER));
        giveActiveLoans(member, limit);

        assertThatThrownBy(() -> service.lend("BC-0001", member.getUsername()))
                .isInstanceOf(MemberNotEligibleException.class)
                .hasMessage(member.getUsername() + " already has " + limit + " items on loan (limit " + limit + ").");
        assertThat(loans.countByMemberAndStatus(member, LoanStatus.ACTIVE)).isEqualTo(limit);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState()).isEqualTo(CopyState.AVAILABLE);
    }

    /**
     * LIB-48: a member who holds more loans than their limit (for example after a limit is lowered) keeps them all
     * and is refused a new one. Passes before the change too; kept as a guard for the acceptance criterion.
     */
    @Test
    void aMemberAboveTheirLimitKeepsTheirLoansAndIsRefusedANewOne() {
        Member member = members.findByUsername("ug.student1").orElseThrow();
        giveActiveLoans(member, 4);

        assertThatThrownBy(() -> service.lend("BC-0001", "ug.student1"))
                .isInstanceOf(MemberNotEligibleException.class)
                .hasMessage("ug.student1 already has 4 items on loan (limit 3).");
        assertThat(loans.countByMemberAndStatus(member, LoanStatus.ACTIVE)).isEqualTo(4);
    }

    @Test
    void returningALoanedCopyClosesTheLoanAtTheClockTimeAndTheCopyIsAvailable() {
        // Lent three days ago; the clock reads Monday 2026-12-07, 10:30 in Istanbul.
        Copy copy = copies.findWithItemByBarcode("BC-0001").orElseThrow();
        Member member = members.findByUsername("ug.student1").orElseThrow();
        Loan lent = loans.save(copy.lendTo(member, NOW.minus(Duration.ofDays(3)), policy));
        copies.save(copy);

        Loan returned = service.returnCopy("BC-0001");

        assertThat(returned).as("the service returns the closed loan").isNotNull();
        Loan stored = loans.findWithCopyAndMemberById(lent.getId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(LoanStatus.RETURNED);
        assertThat(stored.getReturnedAt()).isEqualTo(NOW);
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState())
                .isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void returningACopyThatIsNotOnLoanIsRefusedAndChangesNothing() {
        assertThatThrownBy(() -> service.returnCopy("BC-0001"))
                .isInstanceOf(CopyNotOnLoanException.class)
                .hasMessage("This copy is not on loan and cannot be returned.");

        assertThat(loans.count()).isZero();
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState())
                .isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void aReturnedLoanNoLongerCountsTowardsTheBorrowingLimit() {
        // LIB-30 criterion that needed returns (PR #11 review): 3 loans, one of them returned, may borrow again.
        giveActiveLoans(3);
        service.returnCopy("BC-011");

        assertThatCode(() -> service.lend("BC-0001", "ug.student1"))
                .as("2 active loans and 1 returned loan is below the limit of 3")
                .doesNotThrowAnyException();
        assertThat(loans.count()).isEqualTo(4);
    }

    @Test
    void returningAWithdrawnCopyIsRefusedAndChangesNothing() {
        // There is no withdraw operation yet (LIB-40), so the copy is marked withdrawn directly in the database.
        jdbc.update("UPDATE copies SET state = 'WITHDRAWN' WHERE barcode = 'BC-0001'");

        assertThatThrownBy(() -> service.returnCopy("BC-0001"))
                .isInstanceOf(CopyNotOnLoanException.class)
                .hasMessage("This copy is not on loan and cannot be returned.")
                .extracting(refused -> ((CopyNotOnLoanException) refused).getState())
                .isEqualTo(CopyState.WITHDRAWN);

        assertThat(loans.count()).isZero();
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState())
                .isEqualTo(CopyState.WITHDRAWN);
    }

    @Test
    void lendingAnUnknownBarcodeIsRefusedWithAPlainMessageAndChangesNothing() {
        // FS-01 team assumption: an unknown barcode or username is refused and nothing changes.
        assertThatThrownBy(() -> service.lend("BC-9999", "ug.student1"))
                .isInstanceOf(UnknownRecordException.class)
                .hasMessage("No copy with barcode BC-9999.");

        assertThat(loans.count()).isZero();
    }

    @Test
    void lendingToAnUnknownUsernameIsRefusedWithAPlainMessageAndChangesNothing() {
        assertThatThrownBy(() -> service.lend("BC-0001", "no.such.member"))
                .isInstanceOf(UnknownRecordException.class)
                .hasMessage("No member with username no.such.member.");

        assertThat(loans.count()).isZero();
        assertThat(copies.findWithItemByBarcode("BC-0001").orElseThrow().getState())
                .isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void returningAnUnknownBarcodeIsRefusedWithAPlainMessage() {
        assertThatThrownBy(() -> service.returnCopy("BC-9999"))
                .isInstanceOf(UnknownRecordException.class)
                .hasMessage("No copy with barcode BC-9999.");
    }
}

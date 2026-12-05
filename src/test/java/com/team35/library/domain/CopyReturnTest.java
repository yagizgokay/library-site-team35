package com.team35.library.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** LIB-33: recording the return of a loaned copy. */
class CopyReturnTest {

    private final LoanPeriodPolicy policy = new LoanPeriodPolicy(Map.of(
            MemberCategory.UNDERGRADUATE, 14,
            MemberCategory.GRADUATE, 14,
            MemberCategory.ACADEMIC, 30,
            MemberCategory.ADMINISTRATIVE, 14), ZoneId.of("Europe/Istanbul"), Set.of());

    // Lent Monday 2026-12-07, 10:30 in Istanbul; returned Thursday 2026-12-10, 15:00 in Istanbul.
    private static final Instant LOANED_AT = Instant.parse("2026-12-07T07:30:00Z");
    private static final Instant RETURNED_AT = Instant.parse("2026-12-10T12:00:00Z");

    private final Item item = new Item("9780000000001", "Synthetic Title", "Test Author");
    private final Copy copy = new Copy(item, "BC-0001");
    private final Member member =
            new Member("ug.student1", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER);

    @Test
    void returnedLoanIsClosedAtTheMomentOfReturn() {
        Loan loan = copy.lendTo(member, LOANED_AT, policy);

        loan.returnCopy(RETURNED_AT);

        assertThat(loan.getStatus()).isEqualTo(LoanStatus.RETURNED);
        assertThat(loan.getReturnedAt()).isEqualTo(RETURNED_AT);
    }

    @Test
    void returnedCopyBecomesAvailableAgain() {
        Loan loan = copy.lendTo(member, LOANED_AT, policy);

        loan.returnCopy(RETURNED_AT);

        assertThat(copy.getState()).isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void aLoanThatIsAlreadyReturnedCannotBeReturnedAgainAndKeepsItsMomentOfReturn() {
        Loan loan = copy.lendTo(member, LOANED_AT, policy);
        loan.returnCopy(RETURNED_AT);

        CopyNotOnLoanException refused = catchThrowableOfType(
                () -> loan.returnCopy(RETURNED_AT.plusSeconds(3600)),
                CopyNotOnLoanException.class);

        assertThat(refused).as("returning an already returned loan must be refused").isNotNull();
        assertThat(loan.getStatus()).isEqualTo(LoanStatus.RETURNED);
        assertThat(loan.getReturnedAt()).isEqualTo(RETURNED_AT);
        assertThat(copy.getState()).isEqualTo(CopyState.AVAILABLE);
    }
}

package com.team35.library.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** LIB-29: lending an available copy to a member. */
class CopyLendingTest {

    private final LoanPeriodPolicy policy = new LoanPeriodPolicy(Map.of(
            MemberCategory.UNDERGRADUATE, 14,
            MemberCategory.GRADUATE, 14,
            MemberCategory.ACADEMIC, 30,
            MemberCategory.ADMINISTRATIVE, 14), ZoneId.of("Europe/Istanbul"), Set.of());

    // Monday 2026-12-07, 10:30 in Istanbul; an undergraduate loan is due Monday 2026-12-21.
    private static final Instant LOANED_AT = Instant.parse("2026-12-07T07:30:00Z");

    private final Item item = new Item("9780000000001", "Synthetic Title", "Test Author");
    private final Copy copy = new Copy(item, "BC-0001");
    private final Member member =
            new Member("ug.student1", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER);

    @Test
    void lentCopyBecomesLoaned() {
        copy.lendTo(member, LOANED_AT, policy);

        assertThat(copy.getState()).isEqualTo(CopyState.LOANED);
    }

    @Test
    void lendingCreatesAnActiveLoanForThatCopyAndMember() {
        Loan loan = copy.lendTo(member, LOANED_AT, policy);

        assertThat(loan.getStatus()).isEqualTo(LoanStatus.ACTIVE);
        assertThat(loan.getCopy()).isSameAs(copy);
        assertThat(loan.getMember()).isSameAs(member);
        assertThat(loan.getLoanedAt()).isEqualTo(LOANED_AT);
        assertThat(loan.getDueAt()).isEqualTo(Instant.parse("2026-12-21T07:30:00Z"));
    }

    @Test
    void loanedCopyCannotBeLentAgainAndStaysWithItsFirstLoan() {
        Member other = new Member("ug.student2", "Second Student", MemberCategory.UNDERGRADUATE, Role.MEMBER);
        copy.lendTo(member, LOANED_AT, policy);

        CopyNotAvailableException refused = catchThrowableOfType(
                () -> copy.lendTo(other, LOANED_AT.plusSeconds(60), policy),
                CopyNotAvailableException.class);

        assertThat(refused).as("lending a LOANED copy must be refused").isNotNull();
        assertThat(refused.getState()).isEqualTo(CopyState.LOANED);
        assertThat(copy.getState()).isEqualTo(CopyState.LOANED);
    }

    @Test
    void inactiveMemberCannotBorrowAndTheCopyStaysAvailable() {
        member.deactivate();

        MemberNotEligibleException refused = catchThrowableOfType(
                () -> copy.lendTo(member, LOANED_AT, policy),
                MemberNotEligibleException.class);

        assertThat(refused).as("lending to an inactive member must be refused").isNotNull();
        assertThat(copy.getState()).isEqualTo(CopyState.AVAILABLE);
    }
}

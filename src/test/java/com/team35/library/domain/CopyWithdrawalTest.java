package com.team35.library.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** LIB-40: withdrawing a copy with a reason (UR-06, BR-17, SR-16). */
class CopyWithdrawalTest {

    // Tuesday 2026-12-08, 10:00 in Istanbul.
    private static final Instant NOW = Instant.parse("2026-12-08T07:00:00Z");

    private final LoanPeriodPolicy policy = new LoanPeriodPolicy(Map.of(
            MemberCategory.UNDERGRADUATE, 14,
            MemberCategory.GRADUATE, 14,
            MemberCategory.ACADEMIC, 30,
            MemberCategory.ADMINISTRATIVE, 14), ZoneId.of("Europe/Istanbul"), Set.of());

    private final Item item = new Item("9780000004001", "Synthetic Withdrawal Title", "Test Author");
    private final Copy copy = new Copy(item, "WD-0001");
    private final Member member =
            new Member("wd.student", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER);

    @ParameterizedTest
    @EnumSource(WithdrawalReason.class)
    void anAvailableCopyIsWithdrawnWithItsReasonAndTime(WithdrawalReason reason) {
        copy.withdraw(reason, NOW);

        assertThat(copy.getState()).isEqualTo(CopyState.WITHDRAWN);
        assertThat(copy.getWithdrawalReason()).isEqualTo(reason);
        assertThat(copy.getWithdrawnAt()).isEqualTo(NOW);
    }

    @Test
    void aReasonIsRequiredAndNothingChangesWithoutOne() {
        WithdrawalNotAllowedException refused =
                catchThrowableOfType(() -> copy.withdraw(null, NOW), WithdrawalNotAllowedException.class);

        assertThat(refused).hasMessage("Choose a reason: lost, damaged, outdated or other.");
        assertThat(copy.getState()).isEqualTo(CopyState.AVAILABLE);
        assertThat(copy.getWithdrawalReason()).isNull();
    }

    @Test
    void aLoanedCopyCannotBeWithdrawnAndNothingChanges() {
        copy.lendTo(member, NOW.minus(Duration.ofDays(1)), policy);

        WithdrawalNotAllowedException refused = catchThrowableOfType(
                () -> copy.withdraw(WithdrawalReason.LOST, NOW), WithdrawalNotAllowedException.class);

        assertThat(refused).hasMessage("This copy is on loan and cannot be withdrawn. Record its return first.");
        assertThat(copy.getState()).isEqualTo(CopyState.LOANED);
        assertThat(copy.getWithdrawalReason()).isNull();
    }

    @Test
    void aCopyOnTheHoldShelfCannotBeWithdrawnAndNothingChanges() {
        Reservation reservation = new Reservation(item, member, NOW.minus(Duration.ofDays(2)));
        reservation.setAside(copy, NOW.plus(Duration.ofDays(3)));

        WithdrawalNotAllowedException refused = catchThrowableOfType(
                () -> copy.withdraw(WithdrawalReason.DAMAGED, NOW), WithdrawalNotAllowedException.class);

        assertThat(refused).hasMessage(
                "This copy is held for a reservation and cannot be withdrawn. Cancel the reservation first.");
        assertThat(copy.getState()).isEqualTo(CopyState.RESERVED);
        assertThat(copy.getWithdrawalReason()).isNull();
    }

    @Test
    void aWithdrawnCopyCannotBeWithdrawnAgainAndKeepsItsFirstReason() {
        copy.withdraw(WithdrawalReason.LOST, NOW);

        WithdrawalNotAllowedException refused = catchThrowableOfType(
                () -> copy.withdraw(WithdrawalReason.OUTDATED, NOW.plusSeconds(60)), WithdrawalNotAllowedException.class);

        assertThat(refused).hasMessage("This copy is already withdrawn.");
        assertThat(copy.getWithdrawalReason()).isEqualTo(WithdrawalReason.LOST);
        assertThat(copy.getWithdrawnAt()).isEqualTo(NOW);
    }
}

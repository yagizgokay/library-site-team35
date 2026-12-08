package com.team35.library.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/** LIB-34: a returned copy set aside for a waiting reservation (BR-09, BR-14). */
class ReservationHoldTest {

    private static final Instant RESERVED_AT = Instant.parse("2026-12-01T09:00:00Z");
    private static final Instant HOLD_UNTIL = Instant.parse("2026-12-10T07:30:00Z");

    private final Item item = new Item("9780000000001", "Synthetic Title", "Test Author");
    private final Copy copy = new Copy(item, "BC-0001");
    private final Member member =
            new Member("ug.student1", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER);
    private final Reservation reservation = new Reservation(item, member, RESERVED_AT);

    @Test
    void theReservationBecomesReadyAndHoldsTheCopyUntilTheDeadline() {
        reservation.setAside(copy, HOLD_UNTIL);

        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(reservation.getCopy()).isSameAs(copy);
        assertThat(reservation.getHoldUntil()).isEqualTo(HOLD_UNTIL);
    }

    @Test
    void theCopyIsReservedOnTheHoldShelf() {
        reservation.setAside(copy, HOLD_UNTIL);

        assertThat(copy.getState()).isEqualTo(CopyState.RESERVED);
    }

    @Test
    void anExpiredHoldLeavesTheQueueAndTakesTheCopyOffTheHoldShelf() {
        reservation.setAside(copy, HOLD_UNTIL);

        assertThat(reservation.expire()).isSameAs(copy);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.EXPIRED);
        assertThat(copy.getState()).isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void aWaitingReservationCannotExpire() {
        assertThatThrownBy(reservation::expire).isInstanceOf(IllegalStateException.class);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.WAITING);
    }

    @Test
    void aWaitingReservationCannotBeCollected() {
        LoanPeriodPolicy policy = new LoanPeriodPolicy(java.util.Map.of(
                MemberCategory.UNDERGRADUATE, 14, MemberCategory.GRADUATE, 14,
                MemberCategory.ACADEMIC, 30, MemberCategory.ADMINISTRATIVE, 14),
                java.time.ZoneId.of("Europe/Istanbul"), java.util.Set.of());

        assertThatThrownBy(() -> reservation.collect(HOLD_UNTIL, policy))
                .isInstanceOf(IllegalStateException.class);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.WAITING);
    }
}

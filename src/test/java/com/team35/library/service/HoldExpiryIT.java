package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.Item;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationStatus;
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import com.team35.library.repo.ReservationRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.support.TransactionTemplate;

/** LIB-37: a hold not collected by its deadline expires; the copy goes to the next eligible waiter or the shelf (BR-14, BR-15, SR-09). */
@SpringBootTest
class HoldExpiryIT {

    // Monday 2026-12-07, 10:30 in Istanbul; no exam period is configured, so a new hold lasts 3 days.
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
    private ReservationService reservationService;

    @Autowired
    private LoanService loanService;

    @Autowired
    private TransactionTemplate transactions;

    /** How long the desk keeps its collect transaction open, at most, while the expiry job runs. */
    private static final long DESK_HOLDS_MS = 300;

    private final ExecutorService threads = Executors.newFixedThreadPool(2);

    @Autowired
    private ItemRepository items;

    @Autowired
    private CopyRepository copies;

    @Autowired
    private MemberRepository members;

    @Autowired
    private LoanRepository loans;

    @Autowired
    private ReservationRepository reservations;

    private Item item;

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000000370", "Synthetic Hold Title", "Test Author"));
        members.save(new Member("hold.member", "Hold Member", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        members.save(new Member("next.waiter", "Next Waiter", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        threads.shutdownNow();
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    private Member member(String username) {
        return members.findByUsername(username).orElseThrow();
    }

    /** A copy on the hold shelf for the member, with the given deadline. */
    private Reservation readyUntil(String barcode, String username, Instant holdUntil) {
        Copy copy = copies.save(new Copy(item, barcode));
        Reservation reservation = new Reservation(item, member(username), NOW.minus(Duration.ofDays(10)));
        reservation.setAside(copy, holdUntil);
        copies.save(copy);
        return reservations.save(reservation);
    }

    private Reservation waiting(String username, int hoursAgo) {
        return reservations.save(new Reservation(item, member(username), NOW.minus(Duration.ofHours(hoursAgo))));
    }

    private Reservation reload(Reservation reservation) {
        return reservations.findById(reservation.getId()).orElseThrow();
    }

    private CopyState stateOf(String barcode) {
        return copies.findWithItemByBarcode(barcode).orElseThrow().getState();
    }

    @Test
    void aHoldIsStillValidExactlyAtItsDeadline() {
        Reservation hold = readyUntil("BC-3701", "hold.member", NOW);

        int expired = reservationService.expireHolds();

        assertThat(expired).isZero();
        assertThat(reload(hold).getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(stateOf("BC-3701")).isEqualTo(CopyState.RESERVED);
    }

    @Test
    void anUncollectedHoldPastItsDeadlineExpiresAndTheCopyGoesBackToTheShelf() {
        Reservation hold = readyUntil("BC-3702", "hold.member", NOW.minusSeconds(1));

        int expired = reservationService.expireHolds();

        assertThat(expired).isEqualTo(1);
        assertThat(reload(hold).getStatus()).as("removed from the queue, not re-queued").isEqualTo(ReservationStatus.EXPIRED);
        assertThat(stateOf("BC-3702")).isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void anExpiredHoldPassesTheCopyToTheNextEligibleWaiterWithANewThreeDayHold() {
        Reservation hold = readyUntil("BC-3703", "hold.member", NOW.minus(Duration.ofHours(2)));
        Reservation next = waiting("next.waiter", 24);

        int expired = reservationService.expireHolds();

        assertThat(expired).isEqualTo(1);
        assertThat(reload(hold).getStatus()).isEqualTo(ReservationStatus.EXPIRED);
        Reservation nowReady = reload(next);
        assertThat(nowReady.getStatus()).isEqualTo(ReservationStatus.READY);
        assertThat(nowReady.getHoldUntil()).isEqualTo(NOW.plus(Duration.ofDays(3)));
        assertThat(copies.findWithItemByBarcode("BC-3703").orElseThrow().getState()).isEqualTo(CopyState.RESERVED);
    }

    /**
     * Review of PR #34: the holder collects a hold just past its deadline at the desk while the expiry job runs.
     * The desk keeps its transaction open until the job is done, or for at most {@link #DESK_HOLDS_MS} ms; the latch
     * makes the job start after the desk has collected but before it commits. The collected loan must win: the job
     * must not write the copy back to the shelf over a committed loan (UR-09, S1-Q36).
     */
    @RepeatedTest(3)
    void theExpiryJobDoesNotUndoAHoldCollectedAtTheSameMoment() throws Exception {
        Reservation hold = readyUntil("BC-3705", "hold.member", NOW.minusSeconds(1));
        CountDownLatch deskHasCollected = new CountDownLatch(1);
        CountDownLatch jobIsDone = new CountDownLatch(1);

        Future<?> desk = threads.submit(() -> transactions.executeWithoutResult(status -> {
            loanService.lend("BC-3705", "hold.member");
            deskHasCollected.countDown();
            try {
                jobIsDone.await(DESK_HOLDS_MS, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        Future<Integer> job = threads.submit(() -> {
            deskHasCollected.await();
            try {
                return reservationService.expireHolds();
            } finally {
                jobIsDone.countDown();
            }
        });
        desk.get(10, TimeUnit.SECONDS);
        job.get(10, TimeUnit.SECONDS);

        assertThat(loans.findAll()).as("ACTIVE loans of the copy")
                .filteredOn(loan -> loan.getStatus() == LoanStatus.ACTIVE).hasSize(1);
        assertThat(stateOf("BC-3705")).as("the copy is on loan, not on the shelf").isEqualTo(CopyState.LOANED);
        assertThat(reload(hold).getStatus()).as("the hold was collected, not expired").isEqualTo(ReservationStatus.FULFILLED);
    }

    @Test
    void theMemberWhoseHoldExpiredIsNotGivenTheCopyAgain() {
        Reservation hold = readyUntil("BC-3704", "hold.member", NOW.minus(Duration.ofHours(2)));

        reservationService.expireHolds();

        assertThat(reservations.existsByMemberAndItemAndStatusIn(member("hold.member"), item,
                EnumSet.of(ReservationStatus.WAITING, ReservationStatus.READY)))
                .as("the member must reserve again (BR-15)").isFalse();
        assertThat(reload(hold).getStatus()).isEqualTo(ReservationStatus.EXPIRED);
    }
}

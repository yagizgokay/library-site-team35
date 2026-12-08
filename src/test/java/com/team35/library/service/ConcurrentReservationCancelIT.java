package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationStatus;
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.FineRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import com.team35.library.repo.ReservationRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * LIB-36 (PR #42 review): a member cancels a WAITING reservation at the moment a desk return offers the title's copy to
 * that same reservation (UR-04, UR-09, BR-09, BR-16; ADR-001).
 *
 * <p>The first action runs inside a transaction that it keeps open until the second has finished, or for at most
 * {@link #FIRST_HOLDS_MS} ms; the second runs in between. The latches make this order the same on every run, as in
 * {@link ConcurrentLoanIT}. Whichever comes first, the copy must never be left RESERVED without a READY reservation,
 * and a cancelled reservation must never be given a copy.
 */
@SpringBootTest
class ConcurrentReservationCancelIT {

    private static final long FIRST_HOLDS_MS = 300;

    @Autowired
    private LoanService loanService;

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private TransactionTemplate transactions;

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

    @Autowired
    private FineRepository fines;

    @Autowired
    private LoanPeriodPolicy policy;

    private final ExecutorService desks = Executors.newFixedThreadPool(2);

    private Reservation waiting;

    @BeforeEach
    void seed() {
        Item item = items.save(new Item("9780000003631", "Synthetic Race Title", "Test Author"));
        Member borrower = members.save(new Member("race.borrower", "Race Borrower", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        Member waiter = members.save(new Member("race.waiter", "Race Waiter", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        // The only copy is on loan (lent yesterday, not overdue), and one member waits for it.
        Instant now = Instant.now();
        Copy copy = copies.save(new Copy(item, "BC-3631"));
        loans.save(copy.lendTo(borrower, now.minus(1, ChronoUnit.DAYS), policy));
        copies.save(copy);
        waiting = reservations.save(new Reservation(item, waiter, now.minus(5, ChronoUnit.HOURS)));
    }

    @AfterEach
    void cleanUp() {
        desks.shutdownNow();
        fines.deleteAll();
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    /** Runs {@code first} in a transaction kept open while {@code second} runs; returns what {@code second} threw, or null. */
    private RuntimeException atTheSameMoment(Runnable first, Runnable second) throws Exception {
        CountDownLatch firstHasActed = new CountDownLatch(1);
        CountDownLatch secondIsDone = new CountDownLatch(1);

        Future<?> firstDone = desks.submit(() -> transactions.executeWithoutResult(status -> {
            first.run();
            // Write the changes now (still uncommitted), as they would be just before the commit.
            reservations.flush();
            firstHasActed.countDown();
            try {
                secondIsDone.await(FIRST_HOLDS_MS, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        Future<RuntimeException> secondDone = desks.submit((Callable<RuntimeException>) () -> {
            firstHasActed.await();
            try {
                second.run();
                return null;
            } catch (RuntimeException refused) {
                return refused;
            } finally {
                secondIsDone.countDown();
            }
        });

        firstDone.get(10, TimeUnit.SECONDS);
        return secondDone.get(10, TimeUnit.SECONDS);
    }

    private Reservation reservation() {
        return reservations.findById(waiting.getId()).orElseThrow();
    }

    private CopyState copyState() {
        return copies.findWithItemByBarcode("BC-3631").orElseThrow().getState();
    }

    @RepeatedTest(5)
    void aCancelWhileTheReturnGivesTheSameReservationTheCopyStillFreesTheCopy() throws Exception {
        RuntimeException cancel = atTheSameMoment(
                () -> loanService.recordReturn("BC-3631"),
                () -> reservationService.cancelOwn(waiting.getId(), "race.waiter"));

        assertThat(cancel).as("the member's cancel").isNull();
        assertThat(reservation().getStatus()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(copyState()).as("the copy must not stay on the hold shelf for nobody").isEqualTo(CopyState.AVAILABLE);
    }

    @RepeatedTest(5)
    void aReturnWhileTheSameReservationIsBeingCancelledDoesNotGiveItTheCopy() throws Exception {
        RuntimeException giveBack = atTheSameMoment(
                () -> reservationService.cancelOwn(waiting.getId(), "race.waiter"),
                () -> loanService.recordReturn("BC-3631"));

        assertThat(giveBack).as("the desk return").isNull();
        assertThat(reservation().getStatus()).as("a cancelled reservation must stay cancelled")
                .isEqualTo(ReservationStatus.CANCELLED);
        assertThat(copyState()).as("nobody is waiting any more, so the copy goes back on the shelf")
                .isEqualTo(CopyState.AVAILABLE);
    }
}

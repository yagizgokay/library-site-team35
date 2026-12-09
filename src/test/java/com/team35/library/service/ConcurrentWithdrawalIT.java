package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationStatus;
import com.team35.library.domain.Role;
import com.team35.library.domain.WithdrawalReason;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.FineRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import com.team35.library.repo.ReservationRepository;
import java.time.Instant;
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
 * LIB-66: withdrawals at the same moment as another withdrawal or a reservation of the same title (SR-16, BR-18;
 * Emir Furkan Oymak's review of PR #43). The waiting reservations of a title whose last copy is withdrawn are always
 * cancelled with the reason "title withdrawn", and no WAITING reservation is ever left for a withdrawn title.
 *
 * <p>Desk 1 withdraws inside a transaction that it keeps open until desk 2 has finished, or for at most
 * {@link #DESK_1_HOLDS_MS} ms. Desk 2 acts in between. The latches make this order the same on every run, as in
 * {@code ConcurrentLoanIT}.
 */
@SpringBootTest
class ConcurrentWithdrawalIT {

    private static final long DESK_1_HOLDS_MS = 300;
    private static final String ISBN = "9780000000068";

    @Autowired
    private WithdrawalService withdrawalService;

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

    private final ExecutorService desks = Executors.newFixedThreadPool(2);

    private Item item;

    @BeforeEach
    void seed() {
        item = items.save(new Item(ISBN, "Synthetic Withdrawn Title", "Test Author"));
        members.save(new Member("reserving.member", "Synthetic Reserving Member", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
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

    /** What desk 2 got: null when its action succeeded, otherwise the refusal. */
    private RuntimeException desk2ActsWhileDesk1Withdraws(String desk1Barcode, Callable<?> desk2Action)
            throws Exception {
        CountDownLatch desk1HasWithdrawn = new CountDownLatch(1);
        CountDownLatch desk2IsDone = new CountDownLatch(1);

        Future<?> desk1 = desks.submit(() -> transactions.executeWithoutResult(status -> {
            withdrawalService.withdraw(desk1Barcode, WithdrawalReason.DAMAGED);
            desk1HasWithdrawn.countDown();
            try {
                desk2IsDone.await(DESK_1_HOLDS_MS, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        Future<RuntimeException> desk2 = desks.submit(() -> {
            desk1HasWithdrawn.await();
            try {
                desk2Action.call();
                return null;
            } catch (RuntimeException refused) {
                return refused;
            } finally {
                desk2IsDone.countDown();
            }
        });

        desk1.get(10, TimeUnit.SECONDS);
        return desk2.get(10, TimeUnit.SECONDS);
    }

    @RepeatedTest(5)
    void twoDesksWithdrawingTheLastTwoCopiesAtOnceCancelTheWaitingReservation() throws Exception {
        copies.save(new Copy(item, "BC-6611"));
        copies.save(new Copy(item, "BC-6612"));
        // A reservation made while both copies were out; it is still waiting when they are withdrawn.
        Reservation waiting = reservations.save(new Reservation(item,
                members.findByUsername("reserving.member").orElseThrow(), Instant.now()));

        RuntimeException desk2 = desk2ActsWhileDesk1Withdraws("BC-6611",
                () -> withdrawalService.withdraw("BC-6612", WithdrawalReason.LOST));

        assertThat(desk2).as("both withdrawals succeed").isNull();
        assertThat(copies.findAll()).extracting(Copy::getState).containsOnly(CopyState.WITHDRAWN);
        Reservation after = reservations.findById(waiting.getId()).orElseThrow();
        assertThat(after.getStatus()).as("the waiting reservation of the withdrawn title (BR-18)")
                .isEqualTo(ReservationStatus.CANCELLED);
        assertThat(after.getCancelReason()).isEqualTo("title withdrawn");
    }

    @RepeatedTest(5)
    void aReservationWhileTheLastCopyIsWithdrawnIsRefusedBecauseTheTitleIsWithdrawn() throws Exception {
        copies.save(new Copy(item, "BC-6613"));

        RuntimeException desk2 = desk2ActsWhileDesk1Withdraws("BC-6613",
                () -> reservationService.reserve(ISBN, "reserving.member"));

        assertThat(reservations.findAll()).as("no WAITING reservation for a withdrawn title")
                .noneMatch(r -> r.getStatus() == ReservationStatus.WAITING);
        assertThat(desk2).as("the reservation must be refused").isNotNull();
        assertThat(desk2).hasMessage("All copies of this title are withdrawn; it cannot be reserved.");
    }
}

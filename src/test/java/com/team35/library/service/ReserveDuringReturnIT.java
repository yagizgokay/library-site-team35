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
import java.time.Duration;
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
 * LIB-75: a member reserves a title at the same moment as a desk returns the title's only copy on loan (UR-04, UR-09,
 * SR-08, SR-10, SR-15; BR-09, BR-12; Yağız Gökay's review of PR #55). The system never ends with a WAITING
 * reservation while a copy of the title is on the open shelf: either the reservation is refused because a copy is on
 * the shelf, or the returned copy is set aside for the member.
 *
 * <p>Desk 1 acts inside a transaction that it keeps open until desk 2 has finished, or for at most
 * {@link #DESK_1_HOLDS_MS} ms. Desk 2 acts in between. The latches make this order the same on every run, as in
 * {@code ConcurrentWithdrawalIT}. Both orders are covered: the return first, and the reservation first.
 */
@SpringBootTest
class ReserveDuringReturnIT {

    private static final long DESK_1_HOLDS_MS = 300;
    private static final String ISBN = "9780000000075";
    private static final String BARCODE = "BC-7501";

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

    @BeforeEach
    void seed() {
        Item item = items.save(new Item(ISBN, "Synthetic Reserved While Returned", "Test Author"));
        Member borrower = members.save(new Member("lib75.borrower", "Synthetic Borrower", MemberCategory.GRADUATE,
                Role.MEMBER));
        members.save(new Member("lib75.member", "Synthetic Reserving Member", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
        // The title's only copy, on loan for one day: returned on time, so no fine.
        Copy copy = copies.save(new Copy(item, BARCODE));
        loans.save(copy.lendTo(borrower, Instant.now().minus(Duration.ofDays(1)), policy));
        copies.save(copy);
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
    private RuntimeException desk2ActsWhileDesk1Acts(Runnable desk1Action, Callable<?> desk2Action) throws Exception {
        CountDownLatch desk1HasActed = new CountDownLatch(1);
        CountDownLatch desk2IsDone = new CountDownLatch(1);

        Future<?> desk1 = desks.submit(() -> transactions.executeWithoutResult(status -> {
            desk1Action.run();
            desk1HasActed.countDown();
            try {
                desk2IsDone.await(DESK_1_HOLDS_MS, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        Future<RuntimeException> desk2 = desks.submit(() -> {
            desk1HasActed.await();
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

    private CopyState copyState() {
        return copies.findWithItemByBarcode(BARCODE).orElseThrow().getState();
    }

    @RepeatedTest(5)
    void aReservationWhileTheLastCopyIsBeingReturnedIsRefusedBecauseTheCopyIsOnTheShelf() throws Exception {
        RuntimeException reserving = desk2ActsWhileDesk1Acts(
                () -> loanService.returnCopy(BARCODE),
                () -> reservationService.reserve(ISBN, "lib75.member"));

        assertThat(reservations.findAll()).as("no WAITING reservation while the copy is on the shelf")
                .noneMatch(r -> r.getStatus() == ReservationStatus.WAITING);
        assertThat(copyState()).isEqualTo(CopyState.AVAILABLE);
        assertThat(reserving).as("the reservation must be refused").isNotNull();
        assertThat(reserving).hasMessage("A copy of this title is on the shelf; borrow it at the desk.");
    }

    @RepeatedTest(5)
    void aReturnWhileTheTitleIsBeingReservedSetsTheCopyAsideForTheMember() throws Exception {
        RuntimeException returning = desk2ActsWhileDesk1Acts(
                () -> reservationService.reserve(ISBN, "lib75.member"),
                () -> loanService.returnCopy(BARCODE));

        assertThat(returning).as("the return succeeds").isNull();
        Reservation reservation = reservations.findAll().get(0);
        assertThat(reservation.getStatus()).as("the returned copy is set aside for the member (SR-08)")
                .isEqualTo(ReservationStatus.READY);
        assertThat(copyState()).isEqualTo(CopyState.RESERVED);
    }
}

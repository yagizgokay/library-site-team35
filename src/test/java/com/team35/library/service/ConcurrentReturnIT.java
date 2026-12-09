package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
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
 * LIB-66: two desks return the same copy at the same moment (UR-09, SR-15, BR-08; FS-02 team assumption: one return
 * succeeds, the other gets the BR-08 message and nothing changes for it).
 *
 * <p>Desk 1 returns inside a transaction that it keeps open until desk 2 has finished, or for at most
 * {@link #DESK_1_HOLDS_MS} ms. Desk 2 returns in between. The latches make this order the same on every run, as in
 * {@code ConcurrentLoanIT}.
 */
@SpringBootTest
class ConcurrentReturnIT {

    private static final long DESK_1_HOLDS_MS = 300;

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

    private Item item;
    private Member borrower;

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000000066", "Synthetic Returned Title", "Test Author"));
        borrower = members.save(new Member("borrower", "Synthetic Borrower", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
        members.save(new Member("first.waiter", "Synthetic First Waiter", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        members.save(new Member("second.waiter", "Synthetic Second Waiter", MemberCategory.UNDERGRADUATE,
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

    /** Lends a new copy to the borrower at the given moment (14-day loan). */
    private void lentAt(String barcode, Instant loanedAt) {
        Copy copy = copies.save(new Copy(item, barcode));
        loans.save(copy.lendTo(borrower, loanedAt, policy));
        copies.save(copy);
    }

    /** What desk 2 got: null when its return succeeded, otherwise the refusal. */
    private RuntimeException returnAtTheSameMoment(String barcode) throws Exception {
        CountDownLatch desk1HasReturned = new CountDownLatch(1);
        CountDownLatch desk2IsDone = new CountDownLatch(1);

        Future<?> desk1 = desks.submit(() -> transactions.executeWithoutResult(status -> {
            loanService.returnCopy(barcode);
            desk1HasReturned.countDown();
            try {
                desk2IsDone.await(DESK_1_HOLDS_MS, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        Future<RuntimeException> desk2 = desks.submit(() -> {
            desk1HasReturned.await();
            try {
                loanService.returnCopy(barcode);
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
    void twoDesksReturningTheSameCopyAtOnceReturnItOnceAndHoldItForOneWaiter() throws Exception {
        lentAt("BC-6601", Instant.now().minus(Duration.ofDays(1)));
        reservationService.reserve("9780000000066", "first.waiter");
        reservationService.reserve("9780000000066", "second.waiter");

        RuntimeException desk2 = returnAtTheSameMoment("BC-6601");

        assertThat(desk2).as("desk 2 must be refused").isNotNull();
        assertThat(desk2).hasMessage("This copy is not on loan and cannot be returned.");
        assertThat(loans.findAll()).as("the loan is returned once")
                .filteredOn(loan -> loan.getStatus() == LoanStatus.RETURNED).hasSize(1);
        assertThat(reservations.findAll()).as("one returned copy is held for one member only (SR-15)")
                .filteredOn(r -> r.getStatus() == ReservationStatus.READY).hasSize(1);
        assertThat(reservations.findAll()).as("the second waiter keeps waiting")
                .filteredOn(r -> r.getStatus() == ReservationStatus.WAITING).hasSize(1);
        assertThat(copies.findWithItemByBarcode("BC-6601").orElseThrow().getState()).isEqualTo(CopyState.RESERVED);
    }

    @RepeatedTest(5)
    void twoDesksReturningTheSameLateCopyAtOnceRecordOneFine() throws Exception {
        // Lent 18 days ago with a 14-day loan: four days late, so a fine (BR-11).
        lentAt("BC-6602", Instant.now().minus(Duration.ofDays(18)));

        RuntimeException desk2 = returnAtTheSameMoment("BC-6602");

        assertThat(desk2).as("desk 2 must be refused").isNotNull();
        assertThat(desk2).hasMessage("This copy is not on loan and cannot be returned.");
        assertThat(fines.findAll()).as("one fine for the one late loan").hasSize(1);
        assertThat(copies.findWithItemByBarcode("BC-6602").orElseThrow().getState()).isEqualTo(CopyState.AVAILABLE);
    }
}

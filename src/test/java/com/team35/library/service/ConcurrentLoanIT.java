package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.FineRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import com.team35.library.repo.ReservationRepository;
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
 * LIB-31: two desks acting at the same moment (UR-09, SR-15; S1-Q26, S1-Q27).
 *
 * <p>Desk 1 lends inside a transaction that it keeps open until desk 2 has finished, or for at most
 * {@link #DESK_1_HOLDS_MS} ms. Desk 2 lends in between. Without locking, desk 2 does not see desk 1's
 * uncommitted loan, so both succeed. With locking, desk 2 waits for desk 1 to commit and then sees its loan.
 * The latches make this order the same on every run.
 */
@SpringBootTest
class ConcurrentLoanIT {

    private static final long DESK_1_HOLDS_MS = 300;

    @Autowired
    private LoanService loanService;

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
        item = items.save(new Item("9780000000031", "Synthetic Title", "Test Author"));
        members.save(new Member("first.member", "Synthetic First", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        members.save(new Member("second.member", "Synthetic Second", MemberCategory.UNDERGRADUATE, Role.MEMBER));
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

    /** What desk 2 got: null when its loan succeeded, otherwise the refusal. */
    private RuntimeException lendAtTheSameMoment(String barcode1, String username1, String barcode2, String username2)
            throws Exception {
        CountDownLatch desk1HasLent = new CountDownLatch(1);
        CountDownLatch desk2IsDone = new CountDownLatch(1);

        Future<?> desk1 = desks.submit(() -> transactions.executeWithoutResult(status -> {
            loanService.lend(barcode1, username1);
            desk1HasLent.countDown();
            try {
                desk2IsDone.await(DESK_1_HOLDS_MS, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        Future<RuntimeException> desk2 = desks.submit(() -> {
            desk1HasLent.await();
            try {
                loanService.lend(barcode2, username2);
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
    void twoDesksLendingTheSameCopyAtOnceGiveExactlyOneLoan() throws Exception {
        Copy copy = copies.save(new Copy(item, "BC-0311"));

        RuntimeException desk2 = lendAtTheSameMoment("BC-0311", "first.member", "BC-0311", "second.member");

        assertThat(loans.findAll()).as("ACTIVE loans of the copy")
                .filteredOn(loan -> loan.getStatus() == LoanStatus.ACTIVE).hasSize(1);
        assertThat(desk2).as("desk 2 must be refused").isNotNull();
        assertThat(desk2).hasMessage("Copy was just lent by another desk.");
        assertThat(copies.findById(copy.getId()).orElseThrow().getState()).isEqualTo(CopyState.LOANED);
    }

    @RepeatedTest(5)
    void twoDesksLendingToAMemberWithOneFreeSlotGiveAtMostOneLoan() throws Exception {
        // Borrowing limit 3 (S1-Q09): the member already has 2 loans, so one slot is free.
        copies.save(new Copy(item, "BC-0321"));
        copies.save(new Copy(item, "BC-0322"));
        copies.save(new Copy(item, "BC-0323"));
        copies.save(new Copy(item, "BC-0324"));
        loanService.lend("BC-0321", "first.member");
        loanService.lend("BC-0322", "first.member");

        RuntimeException desk2 = lendAtTheSameMoment("BC-0323", "first.member", "BC-0324", "first.member");

        assertThat(loans.findAll()).as("ACTIVE loans of the member")
                .filteredOn(loan -> loan.getStatus() == LoanStatus.ACTIVE).hasSize(3);
        assertThat(desk2).as("desk 2 must be refused").isNotNull();
        assertThat(desk2).hasMessage("first.member already has 3 items on loan (limit 3).");
        assertThat(copies.findWithItemByBarcode("BC-0324").orElseThrow().getState()).isEqualTo(CopyState.AVAILABLE);
    }
}

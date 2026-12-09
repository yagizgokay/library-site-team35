package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mockingDetails;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.Loan;
import com.team35.library.domain.LoanPeriodPolicy;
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
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.mockito.stubbing.Answer;
import org.springframework.boot.test.mock.mockito.SpyBean;

/**
 * LIB-66, Yağız Gökay's review of PR #54: desk 2 has read the copy's ACTIVE loan but not yet taken its locks; in that
 * gap desk 1 returns the copy and desk 3 lends it to another member. Desk 2 must not return the old loan a second
 * time: the new loan stays ACTIVE, the copy stays LOANED and the first return keeps its time (UR-09, SR-15, BR-08).
 *
 * <p>The loan repository is a spy only to stop desk 2 right after it has read the ACTIVE loan, so that the order of
 * the three desks is the same on every run; the real query still runs.
 */
@SpringBootTest
class ReturnAfterRelendIT {

    @SpyBean
    private LoanRepository loans;

    @Autowired
    private LoanService loanService;

    @Autowired
    private ItemRepository items;

    @Autowired
    private CopyRepository copies;

    @Autowired
    private MemberRepository members;

    @Autowired
    private ReservationRepository reservations;

    @Autowired
    private FineRepository fines;

    @Autowired
    private LoanPeriodPolicy policy;

    private final ExecutorService desks = Executors.newSingleThreadExecutor();

    @BeforeEach
    void seed() {
        Item item = items.save(new Item("9780000000067", "Synthetic Relent Title", "Test Author"));
        Member first = members.save(new Member("first.borrower", "Synthetic First Borrower",
                MemberCategory.UNDERGRADUATE, Role.MEMBER));
        members.save(new Member("next.borrower", "Synthetic Next Borrower", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
        // Lent yesterday with a 14-day loan: on time, so no fine is involved.
        Copy copy = copies.save(new Copy(item, "BC-6603"));
        loans.save(copy.lendTo(first, Instant.now().minus(Duration.ofDays(1)), policy));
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

    @RepeatedTest(5)
    void aReturnThatReadTheLoanBeforeTheCopyWasReturnedAndLentAgainDoesNotReturnItTwice() throws Exception {
        Thread desk2Thread = Thread.currentThread();
        CountDownLatch desk2HasReadTheLoan = new CountDownLatch(1);
        CountDownLatch desk1AndDesk3AreDone = new CountDownLatch(1);
        AtomicReference<Instant> desk1ReturnedAt = new AtomicReference<>();
        // The repository is an interface proxy, so the real query is the spy's default answer, which delegates to it.
        Answer<?> realQuery = mockingDetails(loans).getMockCreationSettings().getDefaultAnswer();
        doAnswer(invocation -> {
            Object loan = realQuery.answer(invocation);
            if (Thread.currentThread() == desk2Thread && desk2HasReadTheLoan.getCount() > 0) {
                desk2HasReadTheLoan.countDown();
                desk1AndDesk3AreDone.await(10, TimeUnit.SECONDS);
            }
            return loan;
        }).when(loans).findByCopyAndStatus(any(), any());

        Future<?> desk1AndDesk3 = desks.submit(() -> {
            try {
                desk2HasReadTheLoan.await(10, TimeUnit.SECONDS);
                long firstLoan = loanService.returnCopy("BC-6603").getId();
                loanService.lend("BC-6603", "next.borrower");
                // The time as stored: the database keeps microseconds, the clock on Linux gives nanoseconds.
                desk1ReturnedAt.set(loans.findById(firstLoan).orElseThrow().getReturnedAt());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                desk1AndDesk3AreDone.countDown();
            }
        });

        RuntimeException desk2 = null;
        try {
            loanService.returnCopy("BC-6603");
        } catch (RuntimeException refused) {
            desk2 = refused;
        }
        desk1AndDesk3.get(10, TimeUnit.SECONDS);

        assertThat(loans.findAll()).as("the new loan to next.borrower is still ACTIVE")
                .filteredOn(loan -> loan.getStatus() == LoanStatus.ACTIVE).hasSize(1);
        assertThat(copies.findWithItemByBarcode("BC-6603").orElseThrow().getState())
                .as("the copy is still on loan to next.borrower").isEqualTo(CopyState.LOANED);
        assertThat(desk2).as("desk 2 must be refused").isNotNull();
        assertThat(desk2).hasMessage("This copy is not on loan and cannot be returned.");
        assertThat(loans.findAll()).as("the first loan is returned once and keeps desk 1's return time")
                .filteredOn(loan -> loan.getStatus() == LoanStatus.RETURNED).singleElement()
                .extracting(Loan::getReturnedAt).isEqualTo(desk1ReturnedAt.get());
    }
}

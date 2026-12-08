package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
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
 * LIB-66: two reservations for one member at the same moment (BR-12, BR-13; İsmet's review of PR #14). Neither a
 * duplicate open reservation of one title nor a sixth open reservation may slip through.
 *
 * <p>Request 1 reserves inside a transaction that it keeps open until request 2 has finished, or for at most
 * {@link #REQUEST_1_HOLDS_MS} ms. Request 2 reserves in between. The latches make this order the same on every run,
 * as in {@code ConcurrentLoanIT}.
 */
@SpringBootTest
class ConcurrentReservationIT {

    private static final long REQUEST_1_HOLDS_MS = 300;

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

    private final ExecutorService requests = Executors.newFixedThreadPool(2);

    private Member holder;

    @BeforeEach
    void seed() {
        holder = members.save(new Member("copy.holder", "Synthetic Copy Holder", MemberCategory.ACADEMIC, Role.MEMBER));
        members.save(new Member("reserving.member", "Synthetic Reserving Member", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        requests.shutdownNow();
        fines.deleteAll();
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    /** A title whose only copy is on loan to another member, so it can be reserved (BR-12). Returns its ISBN. */
    private String titleOnLoan(int n) {
        String isbn = "97800000066" + String.format("%02d", n);
        Item item = items.save(new Item(isbn, "Synthetic Reserved Title " + n, "Test Author"));
        Copy copy = copies.save(new Copy(item, "BC-66R" + n));
        loans.save(copy.lendTo(holder, Instant.now(), policy));
        copies.save(copy);
        return isbn;
    }

    /** What request 2 got: null when its reservation succeeded, otherwise the refusal. */
    private RuntimeException reserveAtTheSameMoment(String isbn1, String isbn2) throws Exception {
        CountDownLatch request1HasReserved = new CountDownLatch(1);
        CountDownLatch request2IsDone = new CountDownLatch(1);

        Future<?> request1 = requests.submit(() -> transactions.executeWithoutResult(status -> {
            reservationService.reserve(isbn1, "reserving.member");
            request1HasReserved.countDown();
            try {
                request2IsDone.await(REQUEST_1_HOLDS_MS, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        Future<RuntimeException> request2 = requests.submit(() -> {
            request1HasReserved.await();
            try {
                reservationService.reserve(isbn2, "reserving.member");
                return null;
            } catch (RuntimeException refused) {
                return refused;
            } finally {
                request2IsDone.countDown();
            }
        });

        request1.get(10, TimeUnit.SECONDS);
        return request2.get(10, TimeUnit.SECONDS);
    }

    private long openReservations() {
        return reservations.findAll().stream()
                .filter(r -> r.getStatus() == ReservationStatus.WAITING || r.getStatus() == ReservationStatus.READY)
                .count();
    }

    @RepeatedTest(5)
    void twoReservationsAtOnceForAMemberWithFourOpenGiveAtMostFive() throws Exception {
        for (int n = 1; n <= 4; n++) {
            reservationService.reserve(titleOnLoan(n), "reserving.member");
        }
        String fifth = titleOnLoan(5);
        String sixth = titleOnLoan(6);

        RuntimeException request2 = reserveAtTheSameMoment(fifth, sixth);

        assertThat(openReservations()).as("open reservations of the member (BR-13)").isEqualTo(5);
        assertThat(request2).as("request 2 must be refused").isNotNull();
        assertThat(request2).hasMessage("You already have 5 open reservations (limit 5).");
    }

    @RepeatedTest(5)
    void twoReservationsOfOneTitleAtOnceGiveOneReservation() throws Exception {
        String title = titleOnLoan(7);

        RuntimeException request2 = reserveAtTheSameMoment(title, title);

        assertThat(openReservations()).as("open reservations of the title for the member (BR-12)").isEqualTo(1);
        assertThat(request2).as("request 2 must be refused").isNotNull();
        assertThat(request2).hasMessage("You have already reserved this title.");
    }
}

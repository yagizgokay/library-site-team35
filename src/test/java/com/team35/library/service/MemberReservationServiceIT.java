package com.team35.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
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
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** LIB-72: a member's own open reservations with status, queue position and pickup deadline (UR-05, SR-13). */
@SpringBootTest
class MemberReservationServiceIT {

    // Tuesday 2026-12-08, 10:00 in Istanbul.
    private static final Instant NOW = Instant.parse("2026-12-08T07:00:00Z");

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneId.of("Europe/Istanbul"));
        }
    }

    @Autowired
    private MemberReservationService memberReservations;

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
    private LoanPeriodPolicy policy;

    private Member me;
    private Member first;
    private Member second;

    @BeforeEach
    void seed() {
        me = members.save(new Member("res.me", "Reservation Me", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        first = members.save(new Member("res.first", "Reservation First", MemberCategory.GRADUATE, Role.MEMBER));
        second = members.save(new Member("res.second", "Reservation Second", MemberCategory.ACADEMIC, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    private Item title(String isbn, String name) {
        return items.save(new Item(isbn, name, "Test Author"));
    }

    private Reservation waiting(Item item, Member member, int hoursAgo) {
        return reservations.save(new Reservation(item, member, NOW.minus(Duration.ofHours(hoursAgo))));
    }

    /** A reservation whose copy is on the hold shelf until the given moment. */
    private Reservation ready(Item item, String barcode, Member member, int hoursAgo, Instant holdUntil) {
        Reservation reservation = waiting(item, member, hoursAgo);
        Copy copy = copies.save(new Copy(item, barcode));
        reservation.setAside(copy, holdUntil);
        copies.save(copy);
        reservations.save(reservation);
        // Keep the instance that holds the real copy, so the test can expire or collect it outside a transaction.
        return reservation;
    }

    @Test
    void theMemberSeesTheirOpenReservationsOldestFirstWithQueuePositionOrPickupDeadline() {
        Item queued = title("9780000007201", "Synthetic Queued Title");
        // Ahead of me: one cancelled reservation (not counted) and two still waiting.
        Reservation gaveUp = waiting(queued, second, 96);
        gaveUp.cancel();
        reservations.save(gaveUp);
        waiting(queued, first, 72);
        waiting(queued, second, 48);
        waiting(queued, me, 24);

        // Ready for me since this morning; valid until Friday 2026-12-11, 10:00 in Istanbul.
        Item held = title("9780000007202", "Synthetic Held Title");
        ready(held, "MR-0001", me, 30, NOW.plus(Duration.ofDays(3)));

        var result = memberReservations.openReservationsOf("res.me");

        assertThat(result)
                .extracting(MemberReservation::title, MemberReservation::status, MemberReservation::queuePosition,
                        MemberReservation::pickupBy)
                .containsExactly(
                        tuple("Synthetic Held Title", ReservationStatus.READY, null,
                                LocalDateTime.of(2026, 12, 11, 10, 0)),
                        tuple("Synthetic Queued Title", ReservationStatus.WAITING, 3, null));
    }

    @Test
    void closedReservationsAndOtherMembersReservationsAreNotListed() {
        Item cancelled = title("9780000007211", "Synthetic Cancelled Title");
        Reservation mine = waiting(cancelled, me, 50);
        mine.cancel();
        reservations.save(mine);

        Item expired = title("9780000007212", "Synthetic Expired Title");
        Reservation lapsed = ready(expired, "MR-0011", me, 100, NOW.minus(Duration.ofHours(1)));
        copies.save(lapsed.expire());
        reservations.save(lapsed);

        Item fulfilled = title("9780000007213", "Synthetic Fulfilled Title");
        Reservation collected = ready(fulfilled, "MR-0012", me, 80, NOW.plus(Duration.ofDays(1)));
        loans.save(collected.collect(NOW, policy));
        copies.save(collected.getCopy());
        reservations.save(collected);

        Item othersOnly = title("9780000007214", "Synthetic Other Members Title");
        waiting(othersOnly, first, 10);
        ready(othersOnly, "MR-0013", second, 20, NOW.plus(Duration.ofDays(2)));

        Item stillOpen = title("9780000007215", "Synthetic Still Open Title");
        waiting(stillOpen, me, 5);

        assertThat(memberReservations.openReservationsOf("res.me"))
                .extracting(MemberReservation::title)
                .containsExactly("Synthetic Still Open Title");
    }
}

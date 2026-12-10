package com.team35.library.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Item;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Reservation;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * LIB-72 acceptance tests: the member's own open reservations on {@code /my/loans}, with a Cancel button that uses
 * the LIB-36 cancel, through MockMvc, the security chain and the real schema (UR-04, UR-05, SR-13).
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "page.reserver", roles = "MEMBER")
class MyReservationsPageIT {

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
    private MockMvc mvc;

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

    private Member me;
    private Member other;

    @BeforeEach
    void seed() {
        me = members.save(new Member("page.reserver", "Page Reserver", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        other = members.save(new Member("page.rival", "Page Rival", MemberCategory.GRADUATE, Role.MEMBER));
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

    private Reservation ready(Item item, String barcode, Member member, int hoursAgo, Instant holdUntil) {
        Reservation reservation = waiting(item, member, hoursAgo);
        Copy copy = copies.save(new Copy(item, barcode));
        reservation.setAside(copy, holdUntil);
        copies.save(copy);
        reservations.save(reservation);
        return reservation;
    }

    private String myPage() throws Exception {
        return mvc.perform(get("/my/loans"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    /** The part of the page between the start of the reservations section and its end. */
    private static String reservationsSection(String page) {
        int start = page.indexOf("id=\"reservations\"");
        assertThat(start).as("the page has a reservations section").isNotNegative();
        return page.substring(start, page.indexOf("</section>", start));
    }

    @Test
    void theMemberSeesEachOpenReservationWithStatusAndQueuePositionOrPickupDeadline() throws Exception {
        Item queued = title("9780000007301", "Synthetic Page Queue");
        waiting(queued, other, 48);
        waiting(queued, me, 24);
        Item held = title("9780000007302", "Synthetic Page Hold");
        ready(held, "MP-0001", me, 30, NOW.plus(Duration.ofDays(3)));

        String section = reservationsSection(myPage());

        assertThat(section).contains(
                "Synthetic Page Queue", "Waiting", "Number 2 in the queue",
                "Synthetic Page Hold", "Ready for pickup", "Pick up by 2026-12-11 10:00");
        assertThat(section.indexOf("Synthetic Page Hold"))
                .as("oldest reservation first")
                .isLessThan(section.indexOf("Synthetic Page Queue"));
    }

    @Test
    void eachOpenReservationHasACancelButtonThatPostsToTheMembersOwnCancel() throws Exception {
        Reservation mine = waiting(title("9780000007311", "Synthetic Page Cancellable"), me, 5);

        String section = reservationsSection(myPage());

        assertThat(section).contains(
                "action=\"/my/reservations/" + mine.getId() + "/cancel\"", "method=\"post\"", "name=\"_csrf\"",
                ">Cancel</button>");
    }

    /** LIB-76 (PR #57 review): a screen reader tells the Cancel buttons apart by the title they cancel. */
    @Test
    void eachCancelButtonIsNamedAfterTheTitleItCancels() throws Exception {
        waiting(title("9780000007351", "Synthetic Page First Named"), me, 6);
        waiting(title("9780000007352", "Synthetic Page Second Named"), me, 5);

        String section = reservationsSection(myPage());

        assertThat(section).contains(
                "<button type=\"submit\" aria-label=\"Cancel reservation of Synthetic Page First Named\">Cancel</button>",
                "<button type=\"submit\" aria-label=\"Cancel reservation of Synthetic Page Second Named\">Cancel</button>");
    }

    @Test
    void afterCancellingTheReservationIsNoLongerListed() throws Exception {
        Reservation mine = waiting(title("9780000007321", "Synthetic Page Soon Gone"), me, 5);

        mvc.perform(post("/my/reservations/{id}/cancel", mine.getId()).with(csrf()))
                .andExpect(status().isOk());

        String section = reservationsSection(myPage());
        assertThat(section).doesNotContain("Synthetic Page Soon Gone").contains("You have no open reservations.");
    }

    @Test
    void anotherMembersReservationsAreNeverShown() throws Exception {
        Item shared = title("9780000007331", "Synthetic Page Shared");
        waiting(shared, me, 10);
        ready(title("9780000007332", "Synthetic Page Theirs Ready"), "MP-0031", other, 20, NOW.plus(Duration.ofDays(1)));
        waiting(title("9780000007333", "Synthetic Page Theirs Waiting"), other, 30);

        String page = myPage();

        assertThat(page).contains("Synthetic Page Shared")
                .doesNotContain("Synthetic Page Theirs Ready", "Synthetic Page Theirs Waiting", "MP-0031",
                        "page.rival", "Page Rival");
    }

    @Test
    void closedReservationsAreNotListedAsOpen() throws Exception {
        Reservation cancelled = waiting(title("9780000007341", "Synthetic Page Cancelled"), me, 50);
        cancelled.cancel();
        reservations.save(cancelled);
        Reservation expired = ready(title("9780000007342", "Synthetic Page Expired"), "MP-0041", me, 100,
                NOW.minus(Duration.ofHours(1)));
        copies.save(expired.expire());
        reservations.save(expired);

        String section = reservationsSection(myPage());

        assertThat(section).doesNotContain("Synthetic Page Cancelled", "Synthetic Page Expired")
                .contains("You have no open reservations.");
    }
}

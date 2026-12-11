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
import com.team35.library.service.ReservationService;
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
 * LIB-41 acceptance tests: the hold shelf list at {@code /librarian/hold-shelf}, through MockMvc, the security chain
 * and the real schema. A librarian sees each copy set aside (READY reservation) with its barcode, title, member and
 * pickup deadline, soonest deadline first (UR-02, UR-04, SR-08, SR-09, UR-08).
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "shelf.librarian", roles = "LIBRARIAN")
class HoldShelfPageIT {

    // Thursday 2026-12-10, 10:00 in Istanbul.
    private static final Instant NOW = Instant.parse("2026-12-10T07:00:00Z");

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

    @Autowired
    private ReservationService reservationService;

    private Member ada;
    private Member bora;

    @BeforeEach
    void seed() {
        ada = members.save(new Member("shelf.ada", "Shelf Ada", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        bora = members.save(new Member("shelf.bora", "Shelf Bora", MemberCategory.GRADUATE, Role.MEMBER));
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
        return reservations.save(reservation);
    }

    private String holdShelf() throws Exception {
        return mvc.perform(get("/librarian/hold-shelf"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void listsEachCopyOnTheHoldShelfWithBarcodeTitleMemberAndDeadlineSoonestFirst() throws Exception {
        ready(title("9780000004101", "Synthetic Shelf Later"), "HS-0001", ada, 10, NOW.plus(Duration.ofHours(70)));
        ready(title("9780000004102", "Synthetic Shelf Sooner"), "HS-0002", bora, 40, NOW.plus(Duration.ofHours(5)));
        waiting(title("9780000004103", "Synthetic Shelf Still Waiting"), ada, 3);

        String page = holdShelf();

        assertThat(page).contains(
                "HS-0001", "Synthetic Shelf Later", "Shelf Ada (shelf.ada)", "2026-12-13 08:00",
                "HS-0002", "Synthetic Shelf Sooner", "Shelf Bora (shelf.bora)", "2026-12-10 15:00");
        assertThat(page.indexOf("HS-0002"))
                .as("soonest deadline first")
                .isLessThan(page.indexOf("HS-0001"));
        assertThat(page).as("a WAITING reservation has no copy on the shelf")
                .doesNotContain("Synthetic Shelf Still Waiting");
    }

    @Test
    void aHoldIsNoLongerListedAfterExpiryRuns() throws Exception {
        ready(title("9780000004111", "Synthetic Shelf Lapsed"), "HS-0011", ada, 80, NOW.minus(Duration.ofMinutes(1)));

        reservationService.expireHolds();

        assertThat(holdShelf()).doesNotContain("Synthetic Shelf Lapsed", "HS-0011")
                .contains("No copies are on the hold shelf.");
    }

    @Test
    @WithMockUser(username = "shelf.ada", roles = "MEMBER")
    void aMemberCannotOpenTheHoldShelf() throws Exception {
        mvc.perform(get("/librarian/hold-shelf")).andExpect(status().isForbidden());
    }

    @Test
    void theDeskLinksToTheHoldShelf() throws Exception {
        String desk = mvc.perform(get("/librarian/desk"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(desk).contains("href=\"/librarian/hold-shelf\"");
    }

    // LIB-80: the hold shelf links to the librarian cancel action (LIB-36), so a reservation can be cancelled without
    // knowing its internal number (NFR-03 task T3).
    @Test
    void eachCopyOnTheHoldShelfHasACancelButtonNamingTheTitleAndMember() throws Exception {
        Reservation hold = ready(title("9780000004121", "Synthetic Shelf Cancel"), "HS-0021", ada, 10,
                NOW.plus(Duration.ofHours(30)));

        String page = holdShelf();

        assertThat(page).contains(
                "action=\"/librarian/reservations/" + hold.getId() + "/cancel\" method=\"post\"",
                "name=\"_csrf\"",
                "aria-label=\"Cancel reservation of Synthetic Shelf Cancel for Shelf Ada\"");
    }

    @Test
    void cancellingFromTheHoldShelfShowsWhereTheCopyGoesAndLinksBackToTheHoldShelf() throws Exception {
        Reservation hold = ready(title("9780000004122", "Synthetic Shelf Back"), "HS-0022", ada, 10,
                NOW.plus(Duration.ofHours(30)));

        String receipt = mvc.perform(post("/librarian/reservations/" + hold.getId() + "/cancel").with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(receipt).contains(
                "Cancelled the reservation of Synthetic Shelf Back for Shelf Ada.",
                "Put copy HS-0022 back on the open shelf.",
                "href=\"/librarian/hold-shelf\"");
        assertThat(holdShelf()).doesNotContain("HS-0022");
    }

    @Test
    @WithMockUser(username = "shelf.bora", roles = "MEMBER")
    void aMemberCannotUseTheLibrarianCancel() throws Exception {
        Reservation hold = ready(title("9780000004123", "Synthetic Shelf Guarded"), "HS-0023", ada, 10,
                NOW.plus(Duration.ofHours(30)));

        mvc.perform(post("/librarian/reservations/" + hold.getId() + "/cancel").with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(reservations.findById(hold.getId()).orElseThrow().getStatus())
                .isEqualTo(com.team35.library.domain.ReservationStatus.READY);
    }
}

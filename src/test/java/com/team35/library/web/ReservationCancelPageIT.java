package com.team35.library.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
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

/** LIB-36 acceptance tests: cancelling a reservation through MockMvc, the security chain and the real schema. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "page.owner", roles = "MEMBER")
class ReservationCancelPageIT {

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

    private Item item;
    private Member owner;
    private Member other;

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000003611", "Synthetic Reserved Title", "Test Author"));
        owner = members.save(new Member("page.owner", "Page Owner", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        other = members.save(new Member("page.other", "Page Other", MemberCategory.GRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    private Reservation waiting(Member member) {
        return reservations.save(new Reservation(item, member, NOW.minus(Duration.ofHours(5))));
    }

    private Reservation ready(String barcode, Member member) {
        Copy copy = copies.save(new Copy(item, barcode));
        Reservation reservation = new Reservation(item, member, NOW.minus(Duration.ofDays(5)));
        reservation.setAside(copy, NOW.plus(Duration.ofDays(2)));
        copies.save(copy);
        return reservations.save(reservation);
    }

    private ReservationStatus statusOf(Reservation reservation) {
        return reservations.findById(reservation.getId()).orElseThrow().getStatus();
    }

    @Test
    void aMemberCancelsTheirOwnReservation() throws Exception {
        Reservation mine = waiting(owner);

        mvc.perform(post("/my/reservations/{id}/cancel", mine.getId()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Your reservation of Synthetic Reserved Title is cancelled.")));

        assertThat(statusOf(mine)).isEqualTo(ReservationStatus.CANCELLED);
    }

    /** LIB-59 acceptance review: a member cancels from My loans (LIB-72), so the receipt leads back there. */
    @Test
    void theMembersReceiptLeadsBackToMyLoans() throws Exception {
        Reservation mine = waiting(owner);

        mvc.perform(post("/my/reservations/{id}/cancel", mine.getId()).with(csrf()))
                .andExpect(status().isOk())
                // The top bar always links to My loans, so check the receipt's own Back button.
                .andExpect(content().string(containsString("class=\"button button-light\" href=\"/my/loans\"")));
    }

    @Test
    void aMemberCannotCancelAnotherMembersReservationAndNothingChanges() throws Exception {
        Reservation theirs = ready("BC-3621", other);

        mvc.perform(post("/my/reservations/{id}/cancel", theirs.getId()).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("No reservation " + theirs.getId() + ".")));

        assertThat(statusOf(theirs)).isEqualTo(ReservationStatus.READY);
        assertThat(copies.findWithItemByBarcode("BC-3621").orElseThrow().getState()).isEqualTo(CopyState.RESERVED);
    }

    @Test
    void aMemberCannotUseTheLibrarianCancelAndNothingChanges() throws Exception {
        Reservation theirs = waiting(other);

        mvc.perform(post("/librarian/reservations/{id}/cancel", theirs.getId()).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(statusOf(theirs)).isEqualTo(ReservationStatus.WAITING);
    }

    @Test
    @WithMockUser(username = "page.librarian", roles = "LIBRARIAN")
    void aLibrarianCancelsAnyReservationAndSeesWhereTheCopyGoes() throws Exception {
        Reservation theirs = ready("BC-3622", other);

        mvc.perform(post("/librarian/reservations/{id}/cancel", theirs.getId()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Cancelled the reservation of Synthetic Reserved Title for Page Other."),
                        containsString("Put copy BC-3622 back on the open shelf."))));

        assertThat(statusOf(theirs)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(copies.findWithItemByBarcode("BC-3622").orElseThrow().getState()).isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    @WithMockUser(username = "page.librarian", roles = "LIBRARIAN")
    void whenTheCopyGoesToTheNextWaiterTheLibrarianIsToldToKeepItOnTheHoldShelf() throws Exception {
        Reservation theirs = ready("BC-3623", other);
        waiting(owner);

        mvc.perform(post("/librarian/reservations/{id}/cancel", theirs.getId()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        containsString("Keep copy BC-3623 on the hold shelf for Page Owner until 2026-12-11 10:00.")));
    }

    @Test
    void aReservationThatIsNoLongerOpenIsRefusedInPlainLanguage() throws Exception {
        Reservation mine = waiting(owner);
        mvc.perform(post("/my/reservations/{id}/cancel", mine.getId()).with(csrf()));

        mvc.perform(post("/my/reservations/{id}/cancel", mine.getId()).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(content().string(
                        containsString("This reservation is no longer open, so it cannot be cancelled.")));
    }
}

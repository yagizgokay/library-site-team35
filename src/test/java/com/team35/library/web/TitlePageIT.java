package com.team35.library.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.Role;
import com.team35.library.domain.WithdrawalReason;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import com.team35.library.repo.ReservationRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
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
import org.springframework.test.web.servlet.MvcResult;

/**
 * LIB-79 acceptance tests (CR-04): the title page at {@code /catalogue/{isbn}}, through MockMvc, the security chain and
 * the real schema. A member sees the title, its copies and when they are due back, and can reserve from it (report
 * §5.4, Figure 11; SR-10, SR-13).
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "tp.member", roles = "MEMBER")
class TitlePageIT {

    // Thursday 2026-12-10, 10:00 in Istanbul.
    private static final ZoneId LIBRARY = ZoneId.of("Europe/Istanbul");
    private static final Instant NOW = Instant.parse("2026-12-10T07:00:00Z");

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, LIBRARY);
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
    private LoanPeriodPolicy policy;

    private Member member;
    private Member borrower;

    @BeforeEach
    void seed() {
        member = members.save(new Member("tp.member", "Title Page Member", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        borrower = members.save(new Member("tp.borrower", "Title Page Borrower", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    /** Lends a new copy on the given day at 10:00; undergraduates get 14 days, due at 23:59:59 library time. */
    private void lend(Item item, String barcode, Member to, LocalDate lentOn) {
        Copy copy = copies.save(new Copy(item, barcode));
        loans.save(copy.lendTo(to, lentOn.atTime(10, 0).atZone(LIBRARY).toInstant(), policy));
        copies.save(copy);
    }

    /** The table row of the page that holds this barcode. */
    private static String rowOf(String page, String barcode) {
        int at = page.indexOf(barcode);
        assertThat(at).as("row of " + barcode).isNotNegative();
        return page.substring(page.lastIndexOf("<tr", at), page.indexOf("</tr>", at));
    }

    private String page(String isbn) throws Exception {
        return mvc.perform(get("/catalogue/" + isbn))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void showsTheTitleAndEachCopyThatIsNotWithdrawnWithItsStateAndDueDate() throws Exception {
        Item item = items.save(new Item("9780000007901", "Synthetic Title Page Mixed", "Ada Writer"));
        copies.save(new Copy(item, "TP-0001"));
        lend(item, "TP-0002", borrower, LocalDate.of(2026, 12, 7));                       // due 2026-12-21
        Copy held = copies.save(new Copy(item, "TP-0003"));
        Reservation reservation = reservations.save(new Reservation(item, borrower, NOW.minus(Duration.ofDays(2))));
        reservation.setAside(held, NOW.plus(Duration.ofDays(2)));
        copies.save(held);
        reservations.save(reservation);
        Copy lost = copies.save(new Copy(item, "TP-0004"));
        lost.withdraw(WithdrawalReason.LOST, NOW.minus(Duration.ofDays(1)));
        copies.save(lost);

        String page = page("9780000007901");

        assertThat(page).contains("Synthetic Title Page Mixed", "Ada Writer", "9780000007901", "1 of 3 available",
                "TP-0001", "<span class=\"label state-available\">Available</span>",
                "TP-0002", "<span class=\"label state-loaned\">On loan</span>", "2026-12-21",
                "TP-0003", "<span class=\"label state-reserved\">On the hold shelf</span>",
                "href=\"/catalogue\"");
        assertThat(page).as("a withdrawn copy is not listed").doesNotContain("TP-0004");
        assertThat(page).as("no member is named (SR-13)")
                .doesNotContain("tp.borrower", "Title Page Borrower");
        assertThat(page).as("a copy is on the shelf, so no next due date and no Reserve button")
                .doesNotContain("Next due", ">Reserve<");
    }

    /** LIB-59 acceptance review (CR-05): a copy past its due day is labelled Overdue, as on My loans (SR-04). */
    @Test
    void aCopyPastItsDueDayIsLabelledOverdue() throws Exception {
        Item item = items.save(new Item("9780000007906", "Synthetic Title Page Late", "Di Writer"));
        lend(item, "TP-0051", borrower, LocalDate.of(2026, 11, 20));   // due 2026-12-04, six days ago
        lend(item, "TP-0052", borrower, LocalDate.of(2026, 11, 26));   // due 2026-12-10, today: not overdue yet

        String page = page("9780000007906");

        // Each label is checked in its own copy's row, so swapped labels would fail.
        assertThat(rowOf(page, "TP-0051")).contains("<span class=\"label state-overdue\">Overdue</span>", "2026-12-04")
                .doesNotContain("On loan");
        assertThat(rowOf(page, "TP-0052")).contains("<span class=\"label state-loaned\">On loan</span>", "2026-12-10")
                .doesNotContain("Overdue");
        assertThat(page).as("still no member is named (SR-13)").doesNotContain("Title Page Borrower");
    }

    @Test
    void withNoCopyOnTheShelfThePageShowsTheNextDueDateAndAReserveButton() throws Exception {
        Item item = items.save(new Item("9780000007902", "Synthetic Title Page Out", "Bo Author"));
        lend(item, "TP-0011", borrower, LocalDate.of(2026, 12, 7));    // due 2026-12-21
        lend(item, "TP-0012", borrower, LocalDate.of(2026, 11, 26));   // due 2026-12-10, today

        String page = page("9780000007902");

        assertThat(page).contains("0 of 2 available", "Next due", "2026-12-10", "2026-12-21",
                "No copy is on the shelf right now.", ">Reserve<");
    }

    @Test
    void reservingFromTheTitlePageReturnsToItWithTheQueuePosition() throws Exception {
        Item item = items.save(new Item("9780000007903", "Synthetic Title Page Queue", "Cy Writer"));
        lend(item, "TP-0021", borrower, LocalDate.of(2026, 12, 7));

        MvcResult reserved = mvc.perform(post("/catalogue/reserve").with(csrf())
                        .param("isbn", "9780000007903").param("from", "title"))
                .andExpect(redirectedUrl("/catalogue/9780000007903"))
                .andReturn();

        String page = mvc.perform(get(reserved.getResponse().getRedirectedUrl()).flashAttrs(reserved.getFlashMap()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(page).contains("You are number 1 in the queue for Synthetic Title Page Queue.");
    }

    @Test
    void aRefusedReservationIsShownOnTheTitlePageInPlainWords() throws Exception {
        Item item = items.save(new Item("9780000007904", "Synthetic Title Page Mine", "Di Author"));
        lend(item, "TP-0031", member, LocalDate.of(2026, 12, 7));

        MvcResult refused = mvc.perform(post("/catalogue/reserve").with(csrf())
                        .param("isbn", "9780000007904").param("from", "title"))
                .andExpect(redirectedUrl("/catalogue/9780000007904"))
                .andReturn();

        String page = mvc.perform(get(refused.getResponse().getRedirectedUrl()).flashAttrs(refused.getFlashMap()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(page).contains("You already have this title on loan.");
        assertThat(reservations.findAll()).isEmpty();
    }

    @Test
    void eachTitleInTheCatalogueListLinksToItsPage() throws Exception {
        items.save(new Item("9780000007905", "Synthetic Title Page Linked", "Ed Writer"));

        String catalogue = mvc.perform(get("/catalogue").param("q", "title page linked"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(catalogue).contains("href=\"/catalogue/9780000007905\"");
    }

    @Test
    void anUnknownIsbnShowsTheNotFoundPage() throws Exception {
        mvc.perform(get("/catalogue/9780000007999")).andExpect(status().isNotFound());
    }
}

package com.team35.library.web;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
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
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * LIB-70 acceptance tests: the catalogue search page at {@code /catalogue}, through MockMvc, the security chain and
 * the real schema (UR-03, UR-08, BR-19, S1-Q08).
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "cat.member", roles = "MEMBER")
class CataloguePageIT {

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

    @Autowired
    private LoanPeriodPolicy policy;

    private Member borrower;

    @BeforeEach
    void seed() {
        borrower = members.save(
                new Member("cat.borrower", "Catalogue Borrower Name", MemberCategory.UNDERGRADUATE, Role.MEMBER));

        // Two copies on the shelf, one on loan.
        Item patterns = items.save(new Item("9780000007001", "Synthetic Catalogue Patterns", "Ada Writer"));
        copies.save(new Copy(patterns, "CP-0001"));
        copies.save(new Copy(patterns, "CP-0002"));
        lend(patterns, "CP-0003", 5);

        // No copy on the shelf: lent 10 days ago (due 2026-12-12) and 3 days ago (due 2026-12-19).
        Item compilers = items.save(new Item("9780000007002", "Synthetic Catalogue Compilers", "Bo Author"));
        lend(compilers, "CC-0001", 3);
        lend(compilers, "CC-0002", 10);
    }

    @AfterEach
    void cleanUp() {
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    private void lend(Item item, String barcode, int daysAgo) {
        Copy copy = copies.save(new Copy(item, barcode));
        loans.save(copy.lendTo(borrower, NOW.minus(Duration.ofDays(daysAgo)), policy));
        copies.save(copy);
    }

    @Test
    void aMemberSearchesByTitleAndSeesTitleAuthorIsbnAndHowManyCopiesAreAvailable() throws Exception {
        mvc.perform(get("/catalogue").param("q", "patterns"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Synthetic Catalogue Patterns"),
                        containsString("Ada Writer"),
                        containsString("9780000007001"),
                        containsString("2 of 3 available"),
                        not(containsString("Synthetic Catalogue Compilers")))));
    }

    @Test
    void aMemberCanAlsoSearchByAuthorOrIsbn() throws Exception {
        mvc.perform(get("/catalogue").param("q", "Bo Author"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Synthetic Catalogue Compilers")));

        mvc.perform(get("/catalogue").param("q", "9780000007001"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Synthetic Catalogue Patterns")));
    }

    @Test
    void whenNoCopyIsAvailableTheEarliestDueDateIsShown() throws Exception {
        mvc.perform(get("/catalogue").param("q", "compilers"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("0 of 2 available"),
                        containsString("Earliest due date: 2026-12-12"),
                        not(containsString("2026-12-19")))));
    }

    /**
     * PR #56 review: SR-12 counts copies out of the non-withdrawn total, so a title whose copies are all withdrawn
     * reads "0 of 0 available" with no due date. Pinned as specified; other wording is a question for the client.
     */
    @Test
    void aTitleWhoseCopiesAreAllWithdrawnShowsZeroOfZeroAndNoDueDate() throws Exception {
        Item gone = items.save(new Item("9780000007003", "Synthetic Catalogue Withdrawn", "Cy Writer"));
        Copy copy = copies.save(new Copy(gone, "CW-0001"));
        copy.withdraw(WithdrawalReason.LOST, NOW.minus(Duration.ofDays(1)));
        copies.save(copy);

        mvc.perform(get("/catalogue").param("q", "withdrawn"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Synthetic Catalogue Withdrawn"),
                        containsString("0 of 0 available"),
                        not(containsString("Earliest due date")))));
    }

    /**
     * PR #56 review: a copy on the hold shelf is neither available nor on loan, so a title whose only copy is held
     * reads "0 of 1 available" with no due date (the due date comes from loans, BR-19). Pinned as specified.
     */
    @Test
    void aTitleWhoseOnlyCopyIsOnTheHoldShelfShowsZeroOfOneAndNoDueDate() throws Exception {
        Item held = items.save(new Item("9780000007004", "Synthetic Catalogue Held", "Di Writer"));
        Copy copy = copies.save(new Copy(held, "CH-0001"));
        Reservation reservation = reservations.save(new Reservation(held, borrower, NOW.minus(Duration.ofDays(2))));
        reservation.setAside(copy, NOW.plus(Duration.ofDays(3)));
        copies.save(copy);
        reservations.save(reservation);

        mvc.perform(get("/catalogue").param("q", "catalogue held"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Synthetic Catalogue Held"),
                        containsString("0 of 1 available"),
                        not(containsString("Earliest due date")))));
    }

    @Test
    void thePageNeverShowsWhoHasACopyOnLoan() throws Exception {
        mvc.perform(get("/catalogue").param("q", "synthetic catalogue"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Synthetic Catalogue Patterns"),
                        containsString("Synthetic Catalogue Compilers"),
                        not(containsString("cat.borrower")),
                        not(containsString("Catalogue Borrower Name")),
                        not(containsString("CP-0003")),
                        not(containsString("CC-0001")))));
    }

    @Test
    void aSearchWithoutMatchesShowsAPlainMessageInsteadOfAnEmptyTable() throws Exception {
        mvc.perform(get("/catalogue").param("q", "no such title"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("No titles match &quot;no such title&quot;."),
                        not(containsString("<table")))));
    }

    @Test
    void openingTheCatalogueListsEveryTitleWithItsAvailability() throws Exception {
        // CR-02 (LIB-77): members see which titles the library has without knowing what to search for.
        mvc.perform(get("/catalogue"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("name=\"q\""),
                        containsString("Synthetic Catalogue Compilers"),
                        containsString("Synthetic Catalogue Patterns"),
                        containsString("2 of 3 available"),
                        containsString("0 of 2 available"),
                        containsString("Earliest due date: 2026-12-12"),
                        containsString("Titles 1–2 of 2"),
                        not(containsString("Enter a title, author or ISBN to search.")),
                        not(containsString("Catalogue Borrower Name")),
                        not(containsString("cat.borrower")),
                        not(containsString("CC-0001")))));
    }

    private void addPagedTitles(int count) {
        for (int n = 1; n <= count; n++) {
            items.save(new Item(String.format("97800000073%02d", n), String.format("Synthetic Paged Title %02d", n),
                    "Pat Pager"));
        }
    }

    @Test
    void nextAndPreviousLinksMoveBetweenPagesAndKeepTheSearch() throws Exception {
        addPagedTitles(25);

        mvc.perform(get("/catalogue").param("q", "paged"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Titles 1–20 of 25"),
                        containsString("Synthetic Paged Title 20"),
                        not(containsString("Synthetic Paged Title 21")),
                        containsString("href=\"/catalogue?q=paged&amp;page=2\" rel=\"next\""),
                        not(containsString("rel=\"prev\"")))));

        mvc.perform(get("/catalogue").param("q", "paged").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Titles 21–25 of 25"),
                        containsString("Synthetic Paged Title 21"),
                        not(containsString("Synthetic Paged Title 20<")),
                        containsString("href=\"/catalogue?q=paged&amp;page=1\" rel=\"prev\""),
                        not(containsString("rel=\"next\"")))));
    }

    @Test
    void theFullListHasPagesTooAndAPagePastTheEndShowsTheLastPage() throws Exception {
        addPagedTitles(25);

        mvc.perform(get("/catalogue"))
                .andExpect(content().string(allOf(
                        containsString("Titles 1–20 of 27"),
                        containsString("href=\"/catalogue?page=2\" rel=\"next\""))));

        mvc.perform(get("/catalogue").param("page", "99"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Titles 21–27 of 27"),
                        containsString("href=\"/catalogue?page=1\" rel=\"prev\""),
                        not(containsString("rel=\"next\"")))));
    }

    @Test
    @WithMockUser(username = "cat.librarian", roles = "LIBRARIAN")
    void aLibrarianCanUseTheCatalogueToo() throws Exception {
        mvc.perform(get("/catalogue").param("q", "patterns"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("2 of 3 available")));
    }

    @Test
    void theStartPageLinksToTheCatalogue() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/catalogue\"")));
    }

    @Test
    @WithAnonymousUser
    void someoneWhoIsNotSignedInIsSentToTheSignInPage() throws Exception {
        mvc.perform(get("/catalogue").param("q", "patterns"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }
}

package com.team35.library.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.ReservationStatus;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * LIB-71 acceptance tests: a member reserves a title from the catalogue page and sees their place in the queue, through
 * MockMvc, the security chain and the real schema (UR-04, SR-10, BR-12, BR-13, S1-Q05, S1-Q14, S1-Q15).
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "res.member", roles = "MEMBER")
class CatalogueReservePageIT {

    /*
     * Tuesday 2026-12-08, 10:00 in Istanbul, with nanoseconds. The database keeps microseconds, so a reservation read
     * back has an earlier time than the one Java made. The pre-project report (section 10.1) recorded a member counting
     * themselves as ahead in the queue because of this; the nanoseconds here (rounded down to .123456) keep that case
     * covered by every test of the queue position.
     */
    private static final Instant NOW = Instant.parse("2026-12-08T07:00:00.123456123Z");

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

    private Member member;
    private Member borrower;
    private Item onLoan;

    @BeforeEach
    void seed() {
        member = members.save(new Member("res.member", "Reserving Member Name", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
        borrower = members.save(new Member("res.borrower", "Borrowing Member Name", MemberCategory.GRADUATE,
                Role.MEMBER));

        // A copy on the shelf: reserving makes no sense, borrow it at the desk.
        Item onShelf = items.save(new Item("9780000007101", "Synthetic Reserve Shelf", "Ada Writer"));
        copies.save(new Copy(onShelf, "RS-0001"));

        // Its only copy is on loan to another member: the title can be reserved.
        onLoan = items.save(new Item("9780000007102", "Synthetic Reserve Queue", "Bo Author"));
        lend(onLoan, "RQ-0001", borrower, 3);
    }

    @AfterEach
    void cleanUp() {
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    private void lend(Item item, String barcode, Member to, int daysAgo) {
        Copy copy = copies.save(new Copy(item, barcode));
        loans.save(copy.lendTo(to, NOW.minus(Duration.ofDays(daysAgo)), policy));
        copies.save(copy);
    }

    private ResultActions reserve(String isbn, String query) throws Exception {
        return mvc.perform(post("/catalogue/reserve").with(csrf()).param("isbn", isbn).param("q", query));
    }

    /** The GET the browser sends after the redirect, with the flash message of the POST. */
    private ResultActions followRedirect(MvcResult post) throws Exception {
        assertThat(post.getResponse().getRedirectedUrl()).as("the reserve form answers with a redirect to the catalogue")
                .startsWith("/catalogue");
        return mvc.perform(get(post.getResponse().getRedirectedUrl()).flashAttrs(post.getFlashMap()))
                .andExpect(status().isOk());
    }

    private long openReservationsOf(Member who) {
        return reservations.findAll().stream()
                .filter(r -> r.getMember().getId().equals(who.getId()))
                .filter(r -> r.getStatus() == ReservationStatus.WAITING || r.getStatus() == ReservationStatus.READY)
                .count();
    }

    @Test
    void onlyATitleWithNoCopyOnTheShelfHasAReserveButton() throws Exception {
        Item withdrawn = items.save(new Item("9780000007103", "Synthetic Reserve Withdrawn", "Cy Writer"));
        Copy lost = copies.save(new Copy(withdrawn, "RW-0001"));
        lost.withdraw(WithdrawalReason.LOST, NOW.minus(Duration.ofDays(1)));
        copies.save(lost);

        mvc.perform(get("/catalogue").param("q", "synthetic reserve"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("aria-label=\"Reserve Synthetic Reserve Queue\""),
                        not(containsString("aria-label=\"Reserve Synthetic Reserve Shelf\"")),
                        not(containsString("aria-label=\"Reserve Synthetic Reserve Withdrawn\"")))));
    }

    @Test
    void reservingShowsTheMemberTheirPlaceInTheQueue() throws Exception {
        MvcResult reserved = reserve("9780000007102", "queue")
                .andExpect(redirectedUrl("/catalogue?q=queue"))
                .andReturn();

        followRedirect(reserved)
                .andExpect(content().string(containsString("You are number 1 in the queue for Synthetic Reserve Queue.")));

        assertThat(reservations.findAll()).singleElement().satisfies(r -> {
            assertThat(r.getMember().getId()).isEqualTo(member.getId());
            assertThat(r.getStatus()).isEqualTo(ReservationStatus.WAITING);
        });
    }

    @Test
    void reservingFromALaterPageOfTheListReturnsToThatPage() throws Exception {
        // LIB-77: the list has pages, so the member comes back to the page they reserved from.
        mvc.perform(post("/catalogue/reserve").with(csrf()).param("isbn", "9780000007102").param("q", "")
                        .param("page", "2"))
                .andExpect(redirectedUrl("/catalogue?q=&page=2"));
    }

    @Test
    void aMemberBehindAnotherSeesTheirNumberButNeverWhoIsAhead() throws Exception {
        Member ahead = members.save(new Member("res.ahead", "Earlier Waiter Name", MemberCategory.ACADEMIC,
                Role.MEMBER));
        reservations.save(new Reservation(onLoan, ahead, NOW.minus(Duration.ofHours(2))));

        MvcResult reserved = reserve("9780000007102", "queue").andReturn();

        followRedirect(reserved)
                .andExpect(content().string(allOf(
                        containsString("You are number 2 in the queue for Synthetic Reserve Queue."),
                        not(containsString("res.ahead")),
                        not(containsString("Earlier Waiter Name")),
                        not(containsString("res.borrower")),
                        not(containsString("Borrowing Member Name")))));
    }

    @Test
    void reservingTheSameTitleAgainIsRefusedInPlainWordsAndChangesNothing() throws Exception {
        reservations.save(new Reservation(onLoan, member, NOW.minus(Duration.ofHours(1))));

        MvcResult refused = reserve("9780000007102", "queue")
                .andExpect(redirectedUrl("/catalogue?q=queue"))
                .andReturn();

        followRedirect(refused)
                .andExpect(content().string(allOf(
                        containsString("You have already reserved this title."),
                        not(containsString("in the queue for")))));
        assertThat(openReservationsOf(member)).isEqualTo(1);
    }

    @Test
    void aSixthOpenReservationIsRefusedInPlainWordsAndChangesNothing() throws Exception {
        for (int i = 1; i <= 5; i++) {
            Item other = items.save(new Item("978000000720" + i, "Synthetic Reserve Other " + i, "Di Writer"));
            lend(other, "RO-000" + i, borrower, 2);
            reservations.save(new Reservation(other, member, NOW.minus(Duration.ofHours(i))));
        }

        followRedirect(reserve("9780000007102", "queue").andReturn())
                .andExpect(content().string(containsString("You already have 5 open reservations (limit 5).")));
        assertThat(openReservationsOf(member)).isEqualTo(5);
    }

    @Test
    void aTitleWithACopyOnTheShelfIsRefusedInPlainWordsAndChangesNothing() throws Exception {
        followRedirect(reserve("9780000007101", "shelf").andReturn())
                .andExpect(content().string(
                        containsString("A copy of this title is on the shelf; borrow it at the desk.")));
        assertThat(reservations.count()).isZero();
    }

    @Test
    void aMemberWithAnOverdueLoanIsRefusedInPlainWordsAndChangesNothing() throws Exception {
        Item late = items.save(new Item("9780000007104", "Synthetic Reserve Late", "Ed Writer"));
        lend(late, "RL-0001", member, 20);

        followRedirect(reserve("9780000007102", "queue").andReturn())
                .andExpect(content().string(
                        containsString("Member res.member cannot reserve: has an overdue loan")));
        assertThat(reservations.count()).isZero();
    }

    @Test
    void anUnknownIsbnIsRefusedInPlainWords() throws Exception {
        followRedirect(reserve("9789999999999", "").andReturn())
                .andExpect(content().string(containsString("No title with ISBN 9789999999999.")));
        assertThat(reservations.count()).isZero();
    }

    @Test
    @WithAnonymousUser
    void someoneWhoIsNotSignedInCannotReserve() throws Exception {
        reserve("9780000007102", "queue")
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
        assertThat(reservations.count()).isZero();
    }
}

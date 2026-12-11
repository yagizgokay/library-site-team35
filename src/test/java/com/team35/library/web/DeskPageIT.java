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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Reservation;
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.FineRepository;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** LIB-39 acceptance tests: the circulation desk page, through MockMvc, the security chain and the real schema. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "lib.desk", roles = "LIBRARIAN")
class DeskPageIT {

    // Monday 2026-12-07, 10:30 in Istanbul; an undergraduate loan made now is due Monday 2026-12-21.
    private static final Instant NOW = Instant.parse("2026-12-07T07:30:00Z");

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
    private FineRepository fines;

    @Autowired
    private ReservationRepository reservations;

    @Autowired
    private LoanPeriodPolicy policy;

    private Item item;
    private Member student;

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000000390", "Synthetic Desk Title", "Test Author"));
        copies.save(new Copy(item, "BC-3910"));
        student = members.save(new Member("desk.student", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        fines.deleteAll();
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    private void lentDaysAgo(String barcode, int days) {
        Copy copy = copies.save(new Copy(item, barcode));
        loans.save(copy.lendTo(student, NOW.minus(Duration.ofDays(days)), policy));
        copies.save(copy);
    }

    @Test
    void theDeskShowsALendFormAndAReturnFormReadyForTheKeyboard() throws Exception {
        mvc.perform(get("/librarian/desk"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("action=\"/librarian/desk/lend/preview\""),
                        containsString("action=\"/librarian/desk/return\""),
                        containsString("name=\"barcode\""),
                        containsString("name=\"username\""),
                        containsString("autofocus"))));
    }

    @Test
    void thePreviewShowsTheMemberTheTitleAndTheDueDateWithAConfirmButtonAndLendsNothing() throws Exception {
        mvc.perform(post("/librarian/desk/lend/preview").with(csrf())
                        .param("barcode", "BC-3910").param("username", "desk.student"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Synthetic Student"),
                        containsString("UNDERGRADUATE"),
                        containsString("0 of 3"),
                        containsString("Synthetic Desk Title"),
                        containsString("2026-12-21"),
                        containsString("action=\"/librarian/desk/lend\""),
                        containsString("Confirm loan"))));

        assertThat(loans.count()).isZero();
    }

    @Test
    void aPreviewThatWouldBeRefusedShowsTheReasonWithoutAConfirmButtonAndKeepsTheInputSelected() throws Exception {
        lentDaysAgo("BC-3911", 3);

        mvc.perform(post("/librarian/desk/lend/preview").with(csrf())
                        .param("barcode", "BC-3911").param("username", "desk.student"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("This copy is on loan, due back on 2026-12-18."),
                        containsString("Synthetic Desk Title"),
                        not(containsString("Confirm loan")),
                        not(containsString("Due date if lent now")),
                        containsString("action=\"/librarian/desk/lend/preview\""),
                        containsString("value=\"BC-3911\""),
                        containsString("focused.select()"))));

        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void confirmingTheLoanLendsTheCopyAndShowsTheDueDate() throws Exception {
        MvcResult lent = mvc.perform(post("/librarian/desk/lend").with(csrf())
                        .param("barcode", "BC-3910").param("username", "desk.student"))
                .andExpect(redirectedUrl("/librarian/desk"))
                .andReturn();

        followRedirect(lent)
                .andExpect(content().string(allOf(
                        containsString("Lent Synthetic Desk Title (BC-3910) to Synthetic Student."),
                        containsString("Due back on 2026-12-21."))));

        assertThat(loans.findAll()).singleElement()
                .satisfies(loan -> assertThat(loan.getStatus()).isEqualTo(LoanStatus.ACTIVE));
        assertThat(copies.findWithItemByBarcode("BC-3910").orElseThrow().getState()).isEqualTo(CopyState.LOANED);
    }

    @Test
    void aRefusedLoanShowsTheReasonInPlainLanguageAndChangesNothing() throws Exception {
        lentDaysAgo("BC-3911", 20);

        mvc.perform(post("/librarian/desk/lend").with(csrf())
                        .param("barcode", "BC-3910").param("username", "desk.student"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("desk.student cannot borrow: 1 overdue item(s)."),
                        not(containsString("Due back on")))));

        assertThat(loans.count()).isEqualTo(1);
        assertThat(copies.findWithItemByBarcode("BC-3910").orElseThrow().getState()).isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    void anUnknownBarcodeInThePreviewIsShownInPlainLanguage() throws Exception {
        mvc.perform(post("/librarian/desk/lend/preview").with(csrf())
                        .param("barcode", "BC-9999").param("username", "desk.student"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("No copy with barcode BC-9999."),
                        not(containsString("Confirm loan")))));
    }

    @Test
    void aLateReturnWithNobodyWaitingShowsTheFineAndTheOpenShelf() throws Exception {
        lentDaysAgo("BC-3912", 18);

        MvcResult returned = mvc.perform(post("/librarian/desk/return").with(csrf()).param("barcode", "BC-3912"))
                .andExpect(redirectedUrl("/librarian/desk"))
                .andReturn();

        followRedirect(returned)
                .andExpect(content().string(allOf(
                        containsString("Returned Synthetic Desk Title (BC-3912)."),
                        containsString("Fine: 30.00 TL, unpaid."),
                        containsString("Put the copy back on the open shelf."))));
    }

    @Test
    void aReturnWithAnEligibleWaiterTellsTheLibrarianToUseTheHoldShelf() throws Exception {
        lentDaysAgo("BC-3913", 3);
        Member waiter = members.save(new Member("desk.waiter", "Waiting Member", MemberCategory.GRADUATE, Role.MEMBER));
        reservations.save(new Reservation(item, waiter, NOW.minus(Duration.ofDays(1))));

        MvcResult returned = mvc.perform(post("/librarian/desk/return").with(csrf()).param("barcode", "BC-3913"))
                .andExpect(redirectedUrl("/librarian/desk"))
                .andReturn();

        followRedirect(returned)
                .andExpect(content().string(allOf(
                        containsString("Returned Synthetic Desk Title (BC-3913)."),
                        containsString("Place the copy on the hold shelf for Waiting Member until 2026-12-10 10:30."),
                        not(containsString("Fine:")))));
    }

    @Test
    void returningACopyThatIsNotOnLoanShowsTheReasonAndChangesNothing() throws Exception {
        mvc.perform(post("/librarian/desk/return").with(csrf()).param("barcode", "BC-3910"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("This copy is not on loan and cannot be returned."),
                        containsString("value=\"BC-3910\""),
                        containsString("focused.select()"))));

        assertThat(copies.findWithItemByBarcode("BC-3910").orElseThrow().getState()).isEqualTo(CopyState.AVAILABLE);
    }

    /** LIB-68: after a successful lend the browser holds a GET, so reloading sends nothing again and shows no refusal. */
    @Test
    void reloadingAfterASuccessfulLendSendsNothingAgainAndShowsNoRefusal() throws Exception {
        MvcResult lent = mvc.perform(post("/librarian/desk/lend").with(csrf())
                        .param("barcode", "BC-3910").param("username", "desk.student"))
                .andExpect(redirectedUrl("/librarian/desk"))
                .andReturn();
        followRedirect(lent);

        mvc.perform(get("/librarian/desk"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Lend a copy"),
                        not(containsString("role=\"alert\"")),
                        not(containsString("not available")))));

        assertThat(loans.count()).isEqualTo(1);
    }

    /** LIB-68: the same for a return; the copy is returned once and the reload shows no "not on loan" refusal. */
    @Test
    void reloadingAfterASuccessfulReturnSendsNothingAgainAndShowsNoRefusal() throws Exception {
        lentDaysAgo("BC-3912", 18);
        MvcResult returned = mvc.perform(post("/librarian/desk/return").with(csrf()).param("barcode", "BC-3912"))
                .andExpect(redirectedUrl("/librarian/desk"))
                .andReturn();
        followRedirect(returned);

        mvc.perform(get("/librarian/desk"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Record a return"),
                        not(containsString("This copy is not on loan and cannot be returned.")))));

        assertThat(fines.count()).isEqualTo(1);
        assertThat(loans.findAll()).singleElement()
                .satisfies(loan -> assertThat(loan.getStatus()).isEqualTo(LoanStatus.RETURNED));
    }

    /** The GET the browser sends after the redirect, carrying the flash attributes of the POST (LIB-68). */
    private ResultActions followRedirect(MvcResult post) throws Exception {
        return mvc.perform(get("/librarian/desk").flashAttrs(post.getFlashMap()))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "desk.student", roles = "MEMBER")
    void aMemberCannotLendOrReturnAtTheDesk() throws Exception {
        mvc.perform(post("/librarian/desk/lend").with(csrf())
                        .param("barcode", "BC-3910").param("username", "desk.student"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/librarian/desk/return").with(csrf()).param("barcode", "BC-3910"))
                .andExpect(status().isForbidden());

        assertThat(loans.count()).isZero();
    }
}

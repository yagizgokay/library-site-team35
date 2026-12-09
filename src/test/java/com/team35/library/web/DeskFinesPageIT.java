package com.team35.library.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Fine;
import com.team35.library.domain.FineStatus;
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
import java.math.BigDecimal;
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
 * LIB-74: a librarian clears a fine from the desk page in two steps, preview then confirm (UR-07, UR-08, SR-14, SR-18;
 * refusal wording OQ-14), through MockMvc, the security chain and the real schema.
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "finedesk.librarian", roles = "LIBRARIAN")
class DeskFinesPageIT {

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
    private FineRepository fines;

    @Autowired
    private LoanPeriodPolicy policy;

    private Item item;
    private Member student;
    private Member librarian;

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000007402", "Synthetic Fine Desk", "Test Author"));
        copies.save(new Copy(item, "FD-0100"));
        student = members.save(new Member("finedesk.student", "Fine Desk Student", MemberCategory.UNDERGRADUATE,
                Role.MEMBER));
        librarian = members.save(new Member("finedesk.librarian", "Fine Desk Librarian", MemberCategory.ADMINISTRATIVE,
                Role.LIBRARIAN));
    }

    @AfterEach
    void cleanUp() {
        fines.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    /** Lends a new copy the given number of days before now (due 14 days later), returns it now and records the fine. */
    private Fine lateReturn(String barcode, int daysAgo, String amount) {
        Copy copy = copies.save(new Copy(item, barcode));
        Loan loan = loans.save(copy.lendTo(student, NOW.minus(Duration.ofDays(daysAgo)), policy));
        copies.save(copy);
        loan.returnCopy(NOW);
        copies.save(copy);
        loans.save(loan);
        return fines.save(new Fine(loan, new BigDecimal(amount), NOW));
    }

    private Fine reload(Fine fine) {
        return fines.findById(fine.getId()).orElseThrow();
    }

    /** Id of the librarian who cleared the fine; the proxy gives its id without loading it outside a session. */
    private Long clearedById(Fine fine) {
        return reload(fine).getClearedBy().getId();
    }

    @Test
    void theDeskHasAFormToLookUpAMembersFines() throws Exception {
        mvc.perform(get("/librarian/desk"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Clear a fine"),
                        containsString("action=\"/librarian/desk/fines\""),
                        containsString("for=\"fines-username\""))));
    }

    @Test
    void theLibrarianSeesTheMembersUnpaidFinesWithTitleBarcodeDaysLateAmountAndTotal() throws Exception {
        // Due 2026-12-02 and 2026-12-04, both returned today: 6 and 4 days late.
        Fine first = lateReturn("FD-0001", 20, "20.00");
        Fine second = lateReturn("FD-0002", 18, "30.00");

        mvc.perform(post("/librarian/desk/fines").with(csrf()).param("username", "finedesk.student"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Fine Desk Student"),
                        containsString("Synthetic Fine Desk"),
                        containsString("FD-0001"),
                        containsString("FD-0002"),
                        containsString(">6<"),
                        containsString(">4<"),
                        containsString("20.00 TL"),
                        containsString("30.00 TL"),
                        containsString("Total unpaid: 50.00 TL"),
                        containsString("action=\"/librarian/desk/fines/preview\""),
                        containsString("value=\"" + first.getId() + "\""),
                        containsString("value=\"" + second.getId() + "\""))));
    }

    @Test
    void aMemberWithoutUnpaidFinesIsToldSo() throws Exception {
        mvc.perform(post("/librarian/desk/fines").with(csrf()).param("username", "finedesk.student"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("finedesk.student has no unpaid fines."),
                        not(containsString("action=\"/librarian/desk/fines/preview\"")))));
    }

    @Test
    void anUnknownUsernameIsShownInPlainLanguage() throws Exception {
        mvc.perform(post("/librarian/desk/fines").with(csrf()).param("username", "nobody.here"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("No member with username nobody.here."),
                        containsString("value=\"nobody.here\""))));
    }

    @Test
    void thePreviewShowsTheFineWithAConfirmButtonAndClearsNothing() throws Exception {
        Fine fine = lateReturn("FD-0011", 20, "20.00");

        mvc.perform(post("/librarian/desk/fines/preview").with(csrf()).param("fineId", fine.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Fine Desk Student (finedesk.student)"),
                        containsString("Synthetic Fine Desk (FD-0011)"),
                        containsString("6 days late"),
                        containsString("20.00 TL"),
                        containsString("action=\"/librarian/desk/fines/clear\""),
                        containsString("Confirm payment and clear"))));

        assertThat(reload(fine).getStatus()).isEqualTo(FineStatus.UNPAID);
    }

    @Test
    void confirmingClearsTheFineShowsAConfirmationAndTheFineIsNoLongerListed() throws Exception {
        Fine cleared = lateReturn("FD-0021", 20, "20.00");
        lateReturn("FD-0022", 18, "30.00");

        mvc.perform(post("/librarian/desk/fines/clear").with(csrf()).param("fineId", cleared.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Cleared the 20.00 TL fine for Synthetic Fine Desk (FD-0021)."),
                        not(containsString("FD-0021</td>")),
                        containsString("FD-0022"),
                        containsString("Total unpaid: 30.00 TL"))));

        Fine after = reload(cleared);
        assertThat(after.getStatus()).isEqualTo(FineStatus.CLEARED);
        assertThat(clearedById(cleared)).isEqualTo(librarian.getId());
        assertThat(after.getClearedAt()).isEqualTo(NOW);
    }

    @Test
    void afterTheLastFineIsClearedTheMemberCanBorrowAgain() throws Exception {
        Fine fine = lateReturn("FD-0031", 20, "20.00");

        mvc.perform(post("/librarian/desk/fines/clear").with(csrf()).param("fineId", fine.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("finedesk.student has no unpaid fines.")));

        mvc.perform(post("/librarian/desk/lend").with(csrf())
                        .param("barcode", "FD-0100").param("username", "finedesk.student"))
                .andExpect(redirectedUrl("/librarian/desk"))
                .andExpect(flash().attribute("lent", "Lent Synthetic Fine Desk (FD-0100) to Fine Desk Student."));
        assertThat(loans.findAll()).filteredOn(loan -> loan.getStatus() == LoanStatus.ACTIVE).hasSize(1);
    }

    @Test
    void clearingAFineThatIsAlreadyClearedShowsTheReasonAndChangesNothing() throws Exception {
        Member otherLibrarian = members.save(new Member("finedesk.other", "Other Librarian",
                MemberCategory.ADMINISTRATIVE, Role.LIBRARIAN));
        Fine fine = lateReturn("FD-0041", 20, "20.00");
        fine.clear(otherLibrarian, NOW.minus(Duration.ofHours(1)));
        fines.save(fine);

        mvc.perform(post("/librarian/desk/fines/preview").with(csrf()).param("fineId", fine.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("This fine is already cleared."),
                        not(containsString("Confirm payment and clear")))));
        mvc.perform(post("/librarian/desk/fines/clear").with(csrf()).param("fineId", fine.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("This fine is already cleared.")));

        Fine after = reload(fine);
        assertThat(clearedById(fine)).isEqualTo(otherLibrarian.getId());
        assertThat(after.getClearedAt()).isEqualTo(NOW.minus(Duration.ofHours(1)));
    }

    @Test
    void anUnknownFineIsShownInPlainLanguage() throws Exception {
        mvc.perform(post("/librarian/desk/fines/preview").with(csrf()).param("fineId", "-1"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("No fine with id -1."),
                        not(containsString("Confirm payment and clear")))));
        mvc.perform(post("/librarian/desk/fines/clear").with(csrf()).param("fineId", "-1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No fine with id -1.")));
    }

    @Test
    @WithMockUser(username = "finedesk.student", roles = "MEMBER")
    void aMemberCannotLookUpPreviewOrClearFines() throws Exception {
        Fine fine = lateReturn("FD-0051", 20, "20.00");

        mvc.perform(post("/librarian/desk/fines").with(csrf()).param("username", "finedesk.student"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/librarian/desk/fines/preview").with(csrf()).param("fineId", fine.getId().toString()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/librarian/desk/fines/clear").with(csrf()).param("fineId", fine.getId().toString()))
                .andExpect(status().isForbidden());

        assertThat(reload(fine).getStatus()).isEqualTo(FineStatus.UNPAID);
    }
}

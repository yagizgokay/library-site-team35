package com.team35.library.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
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

/** LIB-40 acceptance tests: withdrawing a copy at the desk, through MockMvc, the security chain and the real schema. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "lib.desk", roles = "LIBRARIAN")
class WithdrawPageIT {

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

    private Item item;
    private Member student;

    @BeforeEach
    void seed() {
        item = items.save(new Item("9780000004021", "Synthetic Desk Withdrawal", "Test Author"));
        student = members.save(new Member("wdp.student", "Withdrawal Page Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    private CopyState stateOf(String barcode) {
        return copies.findWithItemByBarcode(barcode).orElseThrow().getState();
    }

    @Test
    void theDeskShowsAWithdrawFormWithTheFourReasons() throws Exception {
        mvc.perform(get("/librarian/desk"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("action=\"/librarian/desk/withdraw\""),
                        containsString("name=\"reason\""),
                        containsString("value=\"LOST\""),
                        containsString("value=\"DAMAGED\""),
                        containsString("value=\"OUTDATED\""),
                        containsString("value=\"OTHER\""))));
    }

    @Test
    void anAvailableCopyIsWithdrawnAndTheDeskSaysSo() throws Exception {
        copies.save(new Copy(item, "WD-2001"));
        copies.save(new Copy(item, "WD-2002"));

        mvc.perform(post("/librarian/desk/withdraw").with(csrf()).param("barcode", "WD-2001").param("reason", "DAMAGED"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Withdrew Synthetic Desk Withdrawal (WD-2001): damaged."),
                        not(containsString("reservation(s) cancelled")))));

        assertThat(stateOf("WD-2001")).isEqualTo(CopyState.WITHDRAWN);
    }

    @Test
    void withdrawingTheLastCopyTellsTheLibrarianWhichReservationsWereCancelled() throws Exception {
        copies.save(new Copy(item, "WD-2003"));
        reservations.save(new Reservation(item, student, NOW.minus(Duration.ofHours(3))));

        mvc.perform(post("/librarian/desk/withdraw").with(csrf()).param("barcode", "WD-2003").param("reason", "LOST"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Withdrew Synthetic Desk Withdrawal (WD-2003): lost."),
                        containsString("This was the last copy: 1 waiting reservation(s) cancelled (title withdrawn)."))));
    }

    @Test
    void aLoanedCopyIsRefusedInPlainLanguageAndKeptInTheForm() throws Exception {
        Copy copy = copies.save(new Copy(item, "WD-2004"));
        loans.save(copy.lendTo(student, NOW.minus(Duration.ofDays(1)), policy));
        copies.save(copy);

        mvc.perform(post("/librarian/desk/withdraw").with(csrf()).param("barcode", "WD-2004").param("reason", "LOST"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("This copy is on loan and cannot be withdrawn. Record its return first."),
                        containsString("value=\"WD-2004\""),
                        not(containsString("Withdrew ")))));

        assertThat(stateOf("WD-2004")).isEqualTo(CopyState.LOANED);
    }

    @Test
    void withoutAReasonNothingIsWithdrawn() throws Exception {
        copies.save(new Copy(item, "WD-2005"));

        mvc.perform(post("/librarian/desk/withdraw").with(csrf()).param("barcode", "WD-2005"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Choose a reason: lost, damaged, outdated or other.")));

        assertThat(stateOf("WD-2005")).isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    @WithMockUser(username = "wdp.student", roles = "MEMBER")
    void aMemberCannotWithdrawACopy() throws Exception {
        copies.save(new Copy(item, "WD-2006"));

        mvc.perform(post("/librarian/desk/withdraw").with(csrf()).param("barcode", "WD-2006").param("reason", "LOST"))
                .andExpect(status().isForbidden());

        assertThat(stateOf("WD-2006")).isEqualTo(CopyState.AVAILABLE);
    }
}

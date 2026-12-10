package com.team35.library.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team35.library.domain.Copy;
import com.team35.library.domain.Item;
import com.team35.library.domain.Loan;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import java.time.Clock;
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

/**
 * LIB-78 acceptance tests (CR-03): the active loans list at {@code /librarian/loans}, through MockMvc, the security
 * chain and the real schema. A librarian sees every copy out on loan, overdue loans first, then by due date, 20 per
 * page (report §5.4, Figure 15; UR-08, SR-04).
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "loans.librarian", roles = "LIBRARIAN")
class ActiveLoansPageIT {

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
    private LoanPeriodPolicy policy;

    private Member ada;
    private Member bora;

    @BeforeEach
    void seed() {
        ada = members.save(new Member("al.ada", "Loans Ada", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        bora = members.save(new Member("al.bora", "Loans Bora", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    /** Lends a new copy of a new title on the given day at 10:00; undergraduates get 14 days (due at 23:59:59). */
    private Loan lend(String barcode, String title, Member member, LocalDate lentOn) {
        Item item = items.save(new Item("978-" + barcode, title, "Test Author"));
        Copy copy = copies.save(new Copy(item, barcode));
        Loan loan = loans.save(copy.lendTo(member, lentOn.atTime(10, 0).atZone(LIBRARY).toInstant(), policy));
        copies.save(copy);
        return loan;
    }

    private String page(String query) throws Exception {
        return mvc.perform(get("/librarian/loans" + query))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void listsEveryActiveLoanOverdueFirstThenByDueDateWithALabelThatSaysIt() throws Exception {
        lend("AL-0004", "Synthetic Loans Later", bora, LocalDate.of(2026, 12, 7));      // due 2026-12-21
        lend("AL-0003", "Synthetic Loans Due Today", ada, LocalDate.of(2026, 11, 26));  // due 2026-12-10, today
        lend("AL-0001", "Synthetic Loans Oldest", ada, LocalDate.of(2026, 11, 20));     // due 2026-12-04, overdue
        lend("AL-0002", "Synthetic Loans Late", bora, LocalDate.of(2026, 11, 24));      // due 2026-12-08, overdue

        String page = page("");

        assertThat(page).contains(
                "AL-0001", "Synthetic Loans Oldest", "Loans Ada (al.ada)", "2026-12-04", "2026-11-20",
                "AL-0002", "Synthetic Loans Late", "Loans Bora (al.bora)", "2026-12-08", "2026-11-24",
                "AL-0003", "Synthetic Loans Due Today", "2026-12-10", "2026-11-26",
                "AL-0004", "Synthetic Loans Later", "2026-12-21", "2026-12-07",
                "Loans 1–4 of 4");
        assertThat(page.indexOf("AL-0001")).as("overdue loans first, oldest due date first")
                .isLessThan(page.indexOf("AL-0002"));
        assertThat(page.indexOf("AL-0002")).isLessThan(page.indexOf("AL-0003"));
        assertThat(page.indexOf("AL-0003")).isLessThan(page.indexOf("AL-0004"));
        assertThat(page.split("<span class=\"label state-overdue\">Overdue</span>", -1))
                .as("two overdue loans, each labelled with text").hasSize(3);
        assertThat(page.split("<span class=\"label state-on-time\">On time</span>", -1))
                .as("a loan due today is still on time until 23:59:59").hasSize(3);
    }

    @Test
    void aReturnedLoanIsNotListed() throws Exception {
        Loan returned = lend("AL-0011", "Synthetic Loans Returned", ada, LocalDate.of(2026, 11, 30));
        returned.returnCopy(NOW.minusSeconds(3600));
        loans.save(returned);
        copies.save(returned.getCopy());

        assertThat(page("")).doesNotContain("AL-0011", "Synthetic Loans Returned")
                .contains("No copies are on loan.");
    }

    @Test
    void theListShowsTwentyLoansPerPageAndAPagePastTheEndShowsTheLastPage() throws Exception {
        for (int n = 1; n <= 25; n++) {
            lend(String.format("AP-%04d", n), "Synthetic Loans Paged " + n, n % 2 == 0 ? ada : bora,
                    LocalDate.of(2026, 11, 1).plusDays(n));
        }

        String first = page("");
        assertThat(first).contains("Loans 1–20 of 25", "AP-0020", "href=\"/librarian/loans?page=2\" rel=\"next\"")
                .doesNotContain("AP-0021", "rel=\"prev\"");

        String last = page("?page=99");
        assertThat(last).as("a page past the end shows the last page")
                .contains("Loans 21–25 of 25", "AP-0021", "AP-0025", "href=\"/librarian/loans?page=1\" rel=\"prev\"")
                .doesNotContain("AP-0020<", "rel=\"next\"");
    }

    @Test
    @WithMockUser(username = "al.ada", roles = "MEMBER")
    void aMemberCannotOpenTheActiveLoansList() throws Exception {
        mvc.perform(get("/librarian/loans")).andExpect(status().isForbidden());
    }

    @Test
    void theDeskLinksToTheActiveLoansList() throws Exception {
        String desk = mvc.perform(get("/librarian/desk"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(desk).contains("href=\"/librarian/loans\"");
    }
}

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
import com.team35.library.domain.Loan;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.FineRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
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

/** LIB-32 acceptance tests: the member's own loans page, through MockMvc, the security chain and the real schema. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "page.student", roles = "MEMBER")
class MyLoansPageIT {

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

    private Item software;
    private Item databases;
    private Member student;
    private Member other;

    @BeforeEach
    void seed() {
        software = items.save(new Item("9780000003211", "Synthetic Requirements Engineering", "Test Author"));
        databases = items.save(new Item("9780000003212", "Synthetic Query Processing", "Test Author"));
        student = members.save(new Member("page.student", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        other = members.save(new Member("page.other", "Synthetic Other", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        fines.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    private Loan lend(Item item, String barcode, Member member, int daysAgo) {
        Copy copy = copies.save(new Copy(item, barcode));
        Loan loan = loans.save(copy.lendTo(member, NOW.minus(Duration.ofDays(daysAgo)), policy));
        copies.save(copy);
        return loan;
    }

    /** Two active loans and one returned loan of the student, plus one loan of another member. */
    private void seedLoans() {
        // Lent Monday 2026-12-07, due Monday 2026-12-21.
        lend(software, "PG-0001", student, 1);
        // Lent Wednesday 2026-11-18, due Wednesday 2026-12-02: overdue.
        lend(databases, "PG-0002", student, 20);
        Loan returned = lend(software, "PG-0003", student, 2);
        returned.returnCopy(NOW.minus(Duration.ofHours(1)));
        loans.save(returned);
        lend(databases, "PG-0004", other, 1);
    }

    @Test
    void theMemberSeesTheirTwoActiveLoansWithTitleBarcodeAndDueDateButNotTheReturnedOne() throws Exception {
        seedLoans();

        mvc.perform(get("/my/loans"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Synthetic Requirements Engineering"),
                        containsString("PG-0001"),
                        containsString("2026-12-21"),
                        containsString("Synthetic Query Processing"),
                        containsString("PG-0002"),
                        containsString("2026-12-02"),
                        not(containsString("PG-0003")),
                        not(containsString("PG-0004")))));
    }

    @Test
    void anOverdueLoanIsMarkedAndALoanNotYetDueIsNot() throws Exception {
        seedLoans();

        mvc.perform(get("/my/loans"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("data-barcode=\"PG-0002\" data-overdue=\"true\""),
                        containsString("data-barcode=\"PG-0001\" data-overdue=\"false\""),
                        containsString("Overdue"))));
    }

    @Test
    void aMemberWithNoLoansIsToldSo() throws Exception {
        mvc.perform(get("/my/loans"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("You have no items on loan.")));
    }

    @Test
    @WithMockUser(username = "page.other", roles = "MEMBER")
    void aMemberCannotSeeAnotherMembersLoansEvenByNamingThemInTheRequest() throws Exception {
        seedLoans();

        mvc.perform(get("/my/loans").param("username", "page.student"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("PG-0004"),
                        not(containsString("PG-0001")),
                        not(containsString("PG-0002")),
                        not(containsString("PG-0003")))));
    }

    @Test
    @WithAnonymousUser
    void someoneWhoIsNotSignedInIsSentToTheSignInPage() throws Exception {
        mvc.perform(get("/my/loans"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void theStartPageLinksToTheMembersLoans() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/my/loans\"")));
    }
}

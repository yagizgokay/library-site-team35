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
import com.team35.library.domain.Fine;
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
 * LIB-62 acceptance tests: unpaid fines on the member's own page and in the librarian's loan preview, through MockMvc,
 * the security chain and the real schema (UR-07, SR-13, SR-18).
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "page.fined", roles = "MEMBER")
class MyFinesPageIT {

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
    private Member fined;
    private Member other;

    @BeforeEach
    void seed() {
        software = items.save(new Item("9780000006211", "Synthetic Overdue Patterns", "Test Author"));
        databases = items.save(new Item("9780000006212", "Synthetic Late Indexes", "Test Author"));
        fined = members.save(new Member("page.fined", "Page Fined", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        other = members.save(new Member("page.unrelated", "Page Unrelated", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        fines.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    private void lateReturn(Item item, String barcode, Member member, int daysAgo, Instant returnedAt, String amount) {
        Copy copy = copies.save(new Copy(item, barcode));
        Loan loan = loans.save(copy.lendTo(member, NOW.minus(Duration.ofDays(daysAgo)), policy));
        copies.save(copy);
        loan.returnCopy(returnedAt);
        loans.save(loan);
        fines.save(new Fine(loan, new BigDecimal(amount), returnedAt));
    }

    /** Two fines of the signed-in member (20 TL, 3 days late; 30 TL, 4 days late) and one of another member (70 TL). */
    private void seedFines() {
        lateReturn(software, "PF-0001", fined, 20, Instant.parse("2026-12-05T09:00:00Z"), "20.00");
        lateReturn(databases, "PF-0002", fined, 18, NOW, "30.00");
        lateReturn(databases, "PF-0003", other, 20, NOW, "70.00");
    }

    /** The part of the page between the start of the fines section and its end. */
    private static String finesSection(String page) {
        int start = page.indexOf("id=\"fines\"");
        assertThat(start).as("the page has a fines section").isNotNegative();
        return page.substring(start, page.indexOf("</section>", start));
    }

    @Test
    void theMemberSeesEachUnpaidFineWithTitleDaysLateAmountAndTheTotalOwed() throws Exception {
        seedFines();

        mvc.perform(get("/my/loans"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Unpaid fines"),
                        containsString("Synthetic Overdue Patterns"),
                        containsString("3 days late"),
                        containsString("20.00 TL"),
                        containsString("Synthetic Late Indexes"),
                        containsString("4 days late"),
                        containsString("30.00 TL"),
                        containsString("Total owed: 50.00 TL"))));
    }

    @Test
    void aMemberNeverSeesAnotherMembersFines() throws Exception {
        seedFines();

        mvc.perform(get("/my/loans"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        not(containsString("PF-0003")),
                        not(containsString("70.00 TL")),
                        not(containsString("Total owed: 120.00 TL")))));
    }

    @Test
    void thereIsNoPaymentFormOnlyANoteThatFinesArePaidAtTheDesk() throws Exception {
        seedFines();

        String page = mvc.perform(get("/my/loans"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String section = finesSection(page);
        assertThat(section).contains("Fines are paid at the circulation desk.");
        assertThat(section).doesNotContain("<form", "<input", "<button");
    }

    @Test
    void aMemberWithoutFinesIsToldTheyOweNothing() throws Exception {
        lateReturn(databases, "PF-0011", other, 20, NOW, "70.00");

        mvc.perform(get("/my/loans"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("You have no unpaid fines."),
                        not(containsString("Total owed")))));
    }

    @Test
    @WithMockUser(username = "page.librarian", roles = "LIBRARIAN")
    void theLibrariansLoanPreviewShowsTheMembersTotalUnpaidAmount() throws Exception {
        seedFines();
        copies.save(new Copy(software, "PF-0021"));

        mvc.perform(post("/librarian/desk/lend/preview").with(csrf())
                        .param("barcode", "PF-0021").param("username", "page.fined"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Unpaid fines"),
                        containsString("50.00 TL"))));
    }
}

package com.team35.library.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.team35.library.domain.Copy;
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
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * LIB-73: copy, loan and reservation states are coloured labels that carry the state as text,
 * so the meaning never depends on colour alone.
 */
@SpringBootTest
@AutoConfigureMockMvc
class StatusLabelsIT {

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

    private Member student;

    @BeforeEach
    void seed() {
        student = members.save(new Member("lbl.student", "Synthetic Label Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        members.save(new Member("lbl.other", "Synthetic Label Other", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    private Item title(String isbn, String name) {
        return items.save(new Item(isbn, name, "Test Author"));
    }

    private void lend(Item item, String barcode, Member member, int daysAgo) {
        Copy copy = copies.save(new Copy(item, barcode));
        loans.save(copy.lendTo(member, NOW.minus(Duration.ofDays(daysAgo)), policy));
        copies.save(copy);
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse().getContentAsString();
    }

    @Test
    void loansOnTimeAndOverdueAreLabelled() throws Exception {
        lend(title("9780000007311", "Synthetic Label On Time"), "LB-0001", student, 1);
        lend(title("9780000007312", "Synthetic Label Late"), "LB-0002", student, 20);

        String html = page(get("/my/loans").with(user("lbl.student").roles("MEMBER")));

        assertThat(html).contains(
                "<span class=\"label state-on-loan\">On loan</span>",
                "<span class=\"label state-overdue\">Overdue</span>");
    }

    @Test
    void waitingAndReadyReservationsAreLabelled() throws Exception {
        Item queued = title("9780000007313", "Synthetic Label Queue");
        lend(queued, "LB-0003", members.findByUsername("lbl.other").orElseThrow(), 1);
        reservations.save(new Reservation(queued, student, NOW.minus(Duration.ofHours(2))));
        Item held = title("9780000007314", "Synthetic Label Hold");
        Reservation ready = reservations.save(new Reservation(held, student, NOW.minus(Duration.ofHours(3))));
        Copy copy = copies.save(new Copy(held, "LB-0004"));
        ready.setAside(copy, NOW.plus(Duration.ofDays(3)));
        copies.save(copy);
        reservations.save(ready);

        String html = page(get("/my/loans").with(user("lbl.student").roles("MEMBER")));

        assertThat(html).contains(
                "<span class=\"label state-waiting\">Waiting</span>",
                "<span class=\"label state-ready\">Ready for pickup</span>");
    }

    @Test
    void catalogueAvailabilityIsLabelledWithTheCountAsText() throws Exception {
        Item onShelf = title("9780000007315", "Synthetic Label Shelf");
        copies.save(new Copy(onShelf, "LB-0005"));
        lend(title("9780000007316", "Synthetic Label Gone"), "LB-0006", student, 1);

        String html = page(get("/catalogue").param("q", "Synthetic Label").with(user("lbl.other").roles("MEMBER")));

        assertThat(html).contains(
                "<span class=\"label state-available\">1 of 1 available</span>",
                "<span class=\"label state-none\">0 of 1 available</span>");
    }

    @Test
    void theDeskPreviewLabelsTheCopyStateAndKeepsItsText() throws Exception {
        copies.save(new Copy(title("9780000007317", "Synthetic Label Desk"), "LB-0007"));

        String html = page(post("/librarian/desk/lend/preview").with(csrf())
                .with(user("lbl.librarian").roles("LIBRARIAN"))
                .param("barcode", "LB-0007").param("username", "lbl.student"));

        assertThat(html).contains("LB-0007 (<span class=\"label state-available\">AVAILABLE</span>)");
    }

    /**
     * Found by the LIB-73 UI check: with a Turkish browser the state was lower-cased by the request
     * locale, giving the class "state-avaılable" (dotless ı), so the label lost its colour.
     */
    @Test
    void theCopyStateLabelKeepsItsColourForATurkishBrowser() throws Exception {
        copies.save(new Copy(title("9780000007318", "Synthetic Label Turkish"), "LB-0008"));

        String html = page(post("/librarian/desk/lend/preview").with(csrf())
                .with(user("lbl.librarian").roles("LIBRARIAN"))
                .locale(Locale.forLanguageTag("tr-TR")).header("Accept-Language", "tr-TR")
                .param("barcode", "LB-0008").param("username", "lbl.student"));

        assertThat(html).contains("LB-0008 (<span class=\"label state-available\">AVAILABLE</span>)");
    }
}

package com.team35.library.acceptance;

import static org.assertj.core.api.Assertions.assertThat;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Item;
import com.team35.library.domain.LoanPeriodPolicy;
import com.team35.library.domain.LoanStatus;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.ReservationStatus;
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.FineRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.LoanRepository;
import com.team35.library.repo.MemberRepository;
import com.team35.library.repo.ReservationRepository;
import com.team35.library.service.ReservationService;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import com.gargoylesoftware.htmlunit.FailingHttpStatusCodeException;
import com.gargoylesoftware.htmlunit.WebClient;
import com.gargoylesoftware.htmlunit.html.HtmlForm;
import com.gargoylesoftware.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * LIB-49 acceptance tests for the main circulation workflow.
 *
 * <p>Each scenario starts the real application on a random port and drives it with a headless
 * browser (HtmlUnit): the user signs in on the login page, fills in the forms and presses the
 * buttons. Nothing is posted directly to a controller. Data set-up in the "Given" steps uses the
 * repositories or services only for things the pages do not offer yet (a member's own reservation,
 * UR-04). Linked to user requirements in SRS §13.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class CirculationAcceptanceIT {

    // Tuesday 2026-12-08, 10:00 in Istanbul (as in SC-01). Not in an exam period.
    private static final Instant NOW = Instant.parse("2026-12-08T07:00:00Z");

    // Synthetic test passwords, used only by this test.
    private static final String LIBRARIAN_PASSWORD = "acceptance-librarian-pass";
    private static final String MEMBER_PASSWORD = "acceptance-member-pass";

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneId.of("Europe/Istanbul"));
        }
    }

    @LocalServerPort
    private int port;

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
    private ReservationService reservationService;

    @Autowired
    private LoanPeriodPolicy policy;

    private WebClient browser;
    private Item title;
    private Member student;
    private Member graduate;
    private Member academic;

    @BeforeEach
    void setUp() {
        BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();
        Member librarian = new Member("at.librarian", "Synthetic Librarian", MemberCategory.ADMINISTRATIVE, Role.LIBRARIAN);
        librarian.setPasswordHash(bcrypt.encode(LIBRARIAN_PASSWORD));
        members.save(librarian);
        Member member = new Member("at.member", "Synthetic Member", MemberCategory.UNDERGRADUATE, Role.MEMBER);
        member.setPasswordHash(bcrypt.encode(MEMBER_PASSWORD));
        members.save(member);

        student = members.save(new Member("at.student", "Synthetic Student", MemberCategory.UNDERGRADUATE, Role.MEMBER));
        graduate = members.save(new Member("at.graduate", "Synthetic Graduate", MemberCategory.GRADUATE, Role.MEMBER));
        academic = members.save(new Member("at.academic", "Synthetic Academic", MemberCategory.ACADEMIC, Role.MEMBER));

        title = items.save(new Item("9780000004901", "Synthetic Software Engineering", "Test Author"));
        copies.save(new Copy(title, "AT-0001"));

        browser = new WebClient();
        browser.getOptions().setCssEnabled(false);
        browser.getOptions().setPrintContentOnFailingStatusCode(false);
    }

    @AfterEach
    void tearDown() {
        browser.close();
        fines.deleteAll();
        reservations.deleteAll();
        loans.deleteAll();
        copies.deleteAll();
        items.deleteAll();
        members.deleteAll();
    }

    @Test
    @DisplayName("AT-01 (UR-01, UR-02, UR-08): a librarian lends an available copy and records its return")
    void aLibrarianLendsACopyAndRecordsItsReturn() throws IOException {
        // Given a signed-in librarian at the desk, an AVAILABLE copy and a member with no loans
        HtmlPage desk = signInAndOpenDesk("at.librarian", LIBRARIAN_PASSWORD);

        // When the librarian enters the copy and the member and asks for a preview
        HtmlPage preview = previewLoan(desk, "AT-0001", "at.student");

        // Then the preview shows the member, the copy and the due date, and nothing is lent yet
        assertThat(preview.asNormalizedText()).contains(
                "Check before confirming",
                "Synthetic Student (UNDERGRADUATE)",
                "0 of 3",
                "Synthetic Software Engineering",
                "AT-0001 (AVAILABLE)",
                "2026-12-22");
        assertThat(loans.count()).isZero();

        // When the librarian confirms the loan
        HtmlPage lent = click(preview, "Confirm loan");

        // Then the loan is confirmed with the due date and the copy is on loan
        assertThat(lent.asNormalizedText()).contains(
                "Lent Synthetic Software Engineering (AT-0001) to Synthetic Student.",
                "Due back on 2026-12-22.");
        assertThat(stateOf("AT-0001")).isEqualTo(CopyState.LOANED);

        // When the librarian records the return of the same copy
        HtmlPage returned = recordReturn(lent, "AT-0001");

        // Then the copy goes back to the open shelf, without a fine, and the loan is closed
        assertThat(returned.asNormalizedText())
                .contains("Returned Synthetic Software Engineering (AT-0001).", "Put the copy back on the open shelf.")
                .doesNotContain("Fine:");
        assertThat(stateOf("AT-0001")).isEqualTo(CopyState.AVAILABLE);
        assertThat(loans.findAll()).singleElement()
                .satisfies(loan -> assertThat(loan.getStatus()).isEqualTo(LoanStatus.RETURNED));
    }

    @Test
    @DisplayName("AT-02 (UR-01, UR-02, UR-04): a returned copy is held for the waiting member, who then borrows it")
    void aReturnedCopyIsHeldForTheWaiterAndOnlyTheWaiterCanBorrowIt() throws IOException {
        // Given the only copy is lent at the desk to a student and a graduate has reserved the title
        HtmlPage desk = signInAndOpenDesk("at.librarian", LIBRARIAN_PASSWORD);
        click(previewLoan(desk, "AT-0001", "at.student"), "Confirm loan");
        reservationService.reserve("9780000004901", "at.graduate");

        // When the librarian records the return
        HtmlPage returned = recordReturn(openDesk(), "AT-0001");

        // Then the librarian is told to put the copy on the hold shelf for the graduate for 3 days
        assertThat(returned.asNormalizedText())
                .contains("Returned Synthetic Software Engineering (AT-0001).",
                        "Place the copy on the hold shelf for Synthetic Graduate until 2026-12-11 10:00.")
                .doesNotContain("Put the copy back on the open shelf.");
        assertThat(stateOf("AT-0001")).isEqualTo(CopyState.RESERVED);

        // When the librarian tries to lend the held copy to another member
        HtmlPage refused = previewLoan(openDesk(), "AT-0001", "at.academic");

        // Then the loan is refused with the hold deadline and there is no confirm button
        assertThat(refused.asNormalizedText())
                .contains("This loan would be refused", "This copy is held for another member until 2026-12-11.")
                .doesNotContain("Confirm loan");

        // When the librarian lends the held copy to the graduate who reserved it
        HtmlPage collected = click(previewLoan(openDesk(), "AT-0001", "at.graduate"), "Confirm loan");

        // Then the graduate borrows it and the reservation is fulfilled
        assertThat(collected.asNormalizedText()).contains(
                "Lent Synthetic Software Engineering (AT-0001) to Synthetic Graduate.",
                "Due back on 2026-12-22.");
        assertThat(stateOf("AT-0001")).isEqualTo(CopyState.LOANED);
        assertThat(reservations.findAll()).singleElement()
                .satisfies(r -> assertThat(r.getStatus()).isEqualTo(ReservationStatus.FULFILLED));
    }

    @Test
    @DisplayName("AT-03 (UR-01, BR-02): a loan beyond the borrowing limit is refused and changes nothing")
    void aLoanBeyondTheBorrowingLimitIsRefused() throws IOException {
        // Given an academic member who already has 5 active loans (the ACADEMIC limit since CR-06) and an AVAILABLE copy
        for (int i = 1; i <= 5; i++) {
            Copy copy = copies.save(new Copy(title, "AT-010" + i));
            loans.save(copy.lendTo(academic, NOW, policy));
            copies.save(copy);
        }
        HtmlPage desk = signInAndOpenDesk("at.librarian", LIBRARIAN_PASSWORD);

        // When the librarian asks for a preview of a sixth loan
        HtmlPage preview = previewLoan(desk, "AT-0001", "at.academic");

        // Then the refusal names the member and the limit, no confirm button is offered,
        // and the barcode stays in the form for the next scan
        assertThat(preview.asNormalizedText())
                .contains("This loan would be refused",
                        "at.academic already has 5 items on loan (limit 5).",
                        "5 of 5")
                .doesNotContain("Confirm loan", "Due date if lent now");
        assertThat(preview.getHtmlElementById("lend-barcode").getAttribute("value")).isEqualTo("AT-0001");

        // And nothing changed
        assertThat(loans.count()).isEqualTo(5);
        assertThat(stateOf("AT-0001")).isEqualTo(CopyState.AVAILABLE);
    }

    @Test
    @DisplayName("AT-04 (UR-08): a member who signs in cannot open the circulation desk")
    void aMemberCannotOpenTheDesk() throws IOException {
        // Given a member signed in with their own password
        HtmlPage home = signIn("at.member", MEMBER_PASSWORD);
        assertThat(home.asNormalizedText()).contains("at.member");

        // When the member opens the circulation desk
        // Then access is denied
        assertThat(statusOf("/librarian/desk")).isEqualTo(403);
    }

    // --- steps a user takes in the browser --------------------------------------------------

    private HtmlPage signIn(String username, String password) throws IOException {
        HtmlPage login = browser.getPage(url("/login"));
        HtmlForm form = login.getForms().get(0);
        form.getInputByName("username").type(username);
        form.getInputByName("password").type(password);
        HtmlPage after = form.getOneHtmlElementByAttribute("button", "type", "submit").click();
        assertThat(after.getUrl().getPath()).as("signed in as %s", username).isEqualTo("/");
        return after;
    }

    private HtmlPage signInAndOpenDesk(String username, String password) throws IOException {
        signIn(username, password);
        return openDesk();
    }

    private HtmlPage openDesk() throws IOException {
        HtmlPage desk = browser.getPage(url("/librarian/desk"));
        assertThat(desk.getTitleText()).isEqualTo("Circulation desk");
        return desk;
    }

    private HtmlPage previewLoan(HtmlPage desk, String barcode, String username) throws IOException {
        desk.getHtmlElementById("lend-barcode").type(barcode);
        desk.getHtmlElementById("lend-username").type(username);
        return click(desk, "Preview");
    }

    private HtmlPage recordReturn(HtmlPage desk, String barcode) throws IOException {
        desk.getHtmlElementById("return-barcode").type(barcode);
        return click(desk, "Record return");
    }

    private HtmlPage click(HtmlPage page, String buttonText) throws IOException {
        return page.getDocumentElement()
                .getElementsByTagName("button").stream()
                .filter(button -> button.getTextContent().trim().equals(buttonText))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No button \"" + buttonText + "\" on the page"))
                .click();
    }

    private int statusOf(String path) throws IOException {
        try {
            return browser.getPage(url(path)).getWebResponse().getStatusCode();
        } catch (FailingHttpStatusCodeException e) {
            return e.getStatusCode();
        }
    }

    private CopyState stateOf(String barcode) {
        return copies.findWithItemByBarcode(barcode).orElseThrow().getState();
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }
}

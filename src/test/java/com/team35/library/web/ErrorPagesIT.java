package com.team35.library.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.gargoylesoftware.htmlunit.Page;
import com.gargoylesoftware.htmlunit.WebClient;
import com.gargoylesoftware.htmlunit.html.HtmlAnchor;
import com.gargoylesoftware.htmlunit.html.HtmlForm;
import com.gargoylesoftware.htmlunit.html.HtmlPage;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Role;
import com.team35.library.repo.MemberRepository;
import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * LIB-73: a member who opens a librarian page gets a styled 403 page with a link back home, and an
 * unknown address gets a styled 404 page. Runs the real server, because error pages are rendered on
 * the servlet container's error dispatch, which MockMvc does not perform.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ErrorPagesIT {

    // Synthetic test password, used only by this test.
    private static final String PASSWORD = "error-page-member-pass";

    @LocalServerPort
    private int port;

    @Autowired
    private MemberRepository members;

    private WebClient browser;

    @BeforeEach
    void setUp() throws IOException {
        Member member = new Member("err.member", "Synthetic Error Member", MemberCategory.UNDERGRADUATE, Role.MEMBER);
        member.setPasswordHash(new BCryptPasswordEncoder().encode(PASSWORD));
        members.save(member);

        browser = new WebClient();
        browser.getOptions().setCssEnabled(false);
        browser.getOptions().setThrowExceptionOnFailingStatusCode(false);
        HtmlPage login = browser.getPage(url("/login"));
        HtmlForm form = login.getForms().get(0);
        form.getInputByName("username").type("err.member");
        form.getInputByName("password").type(PASSWORD);
        HtmlPage home = form.getOneHtmlElementByAttribute("button", "type", "submit").click();
        assertThat(home.getUrl().getPath()).isEqualTo("/");
    }

    @AfterEach
    void tearDown() {
        browser.close();
        members.deleteAll();
    }

    @Test
    void aMemberOpeningTheDeskGetsAStyled403PageWithALinkHome() throws IOException {
        HtmlPage page = open("/librarian/desk", 403);

        assertThat(page.getTitleText()).isEqualTo("Not allowed - Library Site");
        assertThat(page.asNormalizedText()).contains(
                "Not allowed", "Sorry, this page is not available to your account.", "err.member", "Log out");
        assertThat(homeLink(page).asNormalizedText()).isEqualTo("Go to the start page");
        assertThat(page.asXml()).doesNotContain("/librarian/desk\"");
    }

    @Test
    void anUnknownAddressGetsAStyled404PageWithALinkHome() throws IOException {
        HtmlPage page = open("/no-such-page", 404);

        assertThat(page.getTitleText()).isEqualTo("Page not found - Library Site");
        assertThat(page.asNormalizedText()).contains("Page not found", "There is no page at this address.");
        assertThat(homeLink(page).asNormalizedText()).isEqualTo("Go to the start page");
    }

    private HtmlPage open(String path, int expectedStatus) throws IOException {
        Page page = browser.getPage(url(path));
        assertThat(page.getWebResponse().getStatusCode()).isEqualTo(expectedStatus);
        assertThat(page).as("an HTML page, not the default error text").isInstanceOf(HtmlPage.class);
        HtmlPage html = (HtmlPage) page;
        assertThat(html.asXml()).contains("href=\"/css/site.css\"", "class=\"topbar\"", "class=\"site-footer\"");
        return html;
    }

    private static HtmlAnchor homeLink(HtmlPage page) {
        return page.getAnchors().stream()
                .filter(anchor -> anchor.getAttribute("class").contains("button"))
                .filter(anchor -> "/".equals(anchor.getHrefAttribute()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No button link back to the start page"));
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }
}

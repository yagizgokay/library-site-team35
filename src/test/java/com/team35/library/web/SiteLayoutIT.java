package com.team35.library.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** LIB-73: every page shares one layout, and the top bar shows only the links of the signed-in role (UR-08). */
@SpringBootTest
@AutoConfigureMockMvc
class SiteLayoutIT {

    private static final RequestPostProcessor MEMBER = user("lay.member").roles("MEMBER");
    private static final RequestPostProcessor LIBRARIAN = user("lay.librarian").roles("LIBRARIAN");

    @Autowired
    private MockMvc mvc;

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse().getContentAsString();
    }

    @Test
    void everyPageUsesTheSharedStylesheetTopBarAndFooter() throws Exception {
        List<MockHttpServletRequestBuilder> pages = List.of(
                get("/login"),
                get("/").with(MEMBER),
                get("/catalogue").with(MEMBER),
                get("/my/loans").with(MEMBER),
                post("/my/reservations/999999/cancel").with(MEMBER).with(csrf()),
                get("/librarian/desk").with(LIBRARIAN),
                get("/librarian/hold-shelf").with(LIBRARIAN));

        for (MockHttpServletRequestBuilder request : pages) {
            String html = page(request);
            assertThat(html)
                    .as(request.toString())
                    .contains("<meta name=\"viewport\"",
                            "href=\"/css/site.css\"",
                            "<header class=\"topbar\">",
                            "<footer class=\"site-footer\">",
                            "<main class=\"container\"");
        }
    }

    @Test
    void aMembersTopBarShowsTheirPagesTheirNameAndLogOutButNotTheDesk() throws Exception {
        String bar = topBar(page(get("/catalogue").with(MEMBER)));

        assertThat(bar).contains("href=\"/\"", "href=\"/catalogue\"", "href=\"/my/loans\"",
                "lay.member", "action=\"/logout\"", "Log out");
        assertThat(bar).doesNotContain("/librarian/");
    }

    @Test
    void aLibrariansTopBarAlsoShowsTheCirculationDesk() throws Exception {
        String bar = topBar(page(get("/").with(LIBRARIAN)));

        assertThat(bar).contains("href=\"/librarian/desk\"", "Circulation desk", "lay.librarian", "Log out");
    }

    @Test
    void theSignInTopBarHasNoPageLinksAndNoLogOut() throws Exception {
        String bar = topBar(page(get("/login")));

        assertThat(bar).contains("Library Site");
        assertThat(bar).doesNotContain("/my/loans", "/catalogue", "/librarian/", "Log out");
    }

    @Test
    void theCurrentPageIsMarkedInTheTopBar() throws Exception {
        String bar = topBar(page(get("/my/loans").with(MEMBER)));

        assertThat(bar).contains("href=\"/my/loans\" aria-current=\"page\"");
        assertThat(bar).doesNotContain("href=\"/catalogue\" aria-current");
    }

    @Test
    void theStylesheetAndIconsLoadBeforeSignIn() throws Exception {
        mvc.perform(get("/css/site.css"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/css"));
        mvc.perform(get("/img/icons.svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/svg+xml"));
    }

    /** The part of the page between the start and the end of the top bar. */
    private static String topBar(String html) {
        int start = html.indexOf("<header class=\"topbar\">");
        assertThat(start).as("the page has a top bar").isNotNegative();
        return html.substring(start, html.indexOf("</header>", start));
    }
}

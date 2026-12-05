package com.team35.library.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.hamcrest.Matchers.containsString;

import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Role;
import com.team35.library.repo.MemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/** LIB-38: sign-in and role-based access, through the real security filter chain and schema. */
@SpringBootTest
@AutoConfigureMockMvc
class SignInIT {

    // Synthetic test passwords, not used anywhere else.
    private static final String MEMBER_PASSWORD = "member-test-pass";
    private static final String LIBRARIAN_PASSWORD = "librarian-test-pass";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private MemberRepository members;

    @BeforeEach
    void seed() {
        BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();
        Member member = new Member("ug.member", "Synthetic Member", MemberCategory.UNDERGRADUATE, Role.MEMBER);
        member.setPasswordHash(bcrypt.encode(MEMBER_PASSWORD));
        members.save(member);
        Member librarian = new Member("lib.desk", "Synthetic Librarian", MemberCategory.ADMINISTRATIVE, Role.LIBRARIAN);
        librarian.setPasswordHash(bcrypt.encode(LIBRARIAN_PASSWORD));
        members.save(librarian);
        Member plain = new Member("ug.plain", "Synthetic Plain", MemberCategory.UNDERGRADUATE, Role.MEMBER);
        plain.setPasswordHash(MEMBER_PASSWORD);
        members.save(plain);
        members.save(new Member("ug.nopass", "Synthetic No Password", MemberCategory.UNDERGRADUATE, Role.MEMBER));
    }

    @AfterEach
    void cleanUp() {
        members.deleteAll();
    }

    @Test
    void anAnonymousUserIsRedirectedToSignInForProtectedPages() throws Exception {
        mvc.perform(get("/librarian/desk"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void theHealthCheckStaysOpenForDeploymentChecks() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void aMemberSignsInWithTheirPasswordAndGetsTheMemberRole() throws Exception {
        mvc.perform(formLogin("/login").user("ug.member").password(MEMBER_PASSWORD))
                .andExpect(authenticated().withUsername("ug.member").withRoles("MEMBER"))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void aLibrarianSignsInWithTheirPasswordAndGetsTheLibrarianRole() throws Exception {
        mvc.perform(formLogin("/login").user("lib.desk").password(LIBRARIAN_PASSWORD))
                .andExpect(authenticated().withUsername("lib.desk").withRoles("LIBRARIAN"));
    }

    @Test
    void aWrongPasswordIsRefused() throws Exception {
        mvc.perform(formLogin("/login").user("ug.member").password("wrong-pass"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void aPasswordStoredWithoutBcryptOrNoPasswordAtAllCannotSignIn() throws Exception {
        mvc.perform(formLogin("/login").user("ug.plain").password(MEMBER_PASSWORD))
                .andExpect(unauthenticated());
        mvc.perform(formLogin("/login").user("ug.nopass").password(""))
                .andExpect(unauthenticated());
    }

    @Test
    void aSignedInMemberOpeningTheLibrarianDeskGets403() throws Exception {
        MockHttpSession session = signIn("ug.member", MEMBER_PASSWORD);

        mvc.perform(get("/librarian/desk").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/").session(session)).andExpect(status().isOk());
    }

    @Test
    void aSignedInLibrarianCanOpenTheLibrarianDesk() throws Exception {
        MockHttpSession session = signIn("lib.desk", LIBRARIAN_PASSWORD);

        mvc.perform(get("/librarian/desk").session(session)).andExpect(status().isOk());
        mvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Signed in as <strong>lib.desk</strong>")));
    }

    @Test
    void afterSigningOutTheProtectedPagesNeedSignInAgain() throws Exception {
        MockHttpSession session = signIn("ug.member", MEMBER_PASSWORD);

        mvc.perform(post("/logout").session(session).with(csrf())).andExpect(redirectedUrl("/login?logout"));
        mvc.perform(get("/").session(session)).andExpect(status().is3xxRedirection());
    }

    /** Signs in through the real form and returns the session, as a browser would keep it. */
    private MockHttpSession signIn(String username, String password) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin("/login").user(username).password(password))
                .andExpect(authenticated())
                .andReturn().getRequest().getSession(false);
    }
}

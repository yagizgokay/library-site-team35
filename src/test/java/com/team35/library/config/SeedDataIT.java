package com.team35.library.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team35.library.domain.Copy;
import com.team35.library.domain.CopyState;
import com.team35.library.domain.Member;
import com.team35.library.domain.MemberCategory;
import com.team35.library.domain.Role;
import com.team35.library.repo.CopyRepository;
import com.team35.library.repo.ItemRepository;
import com.team35.library.repo.MemberRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * LIB-28: the synthetic seed loads on startup with the real schema (Flyway V1–V6, ddl validate) and
 * signs in. Uses its own in-memory database so the seeded rows never reach the other integration tests.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:seed-it;DB_CLOSE_DELAY=-1",
        // Synthetic test value for the seeded accounts, used only by this test.
        "library.seed.password=seed-test-pass"})
@ActiveProfiles("seed")
@AutoConfigureMockMvc
class SeedDataIT {

    private static final String PASSWORD = "seed-test-pass";

    @Autowired
    private SeedData seedData;

    @Autowired
    private MemberRepository members;

    @Autowired
    private ItemRepository items;

    @Autowired
    private CopyRepository copies;

    @Autowired
    private MockMvc mvc;

    @Test
    void theSeedLoadsStudentsAcademicsOneLibrarianTitlesAndCopies() {
        assertThat(members.count()).isEqualTo(SeedData.MEMBERS.size());
        assertThat(members.findAll()).extracting(Member::getCategory)
                .contains(MemberCategory.UNDERGRADUATE, MemberCategory.GRADUATE, MemberCategory.ACADEMIC);
        assertThat(members.findAll()).filteredOn(member -> member.getRole() == Role.LIBRARIAN).hasSize(1);
        assertThat(members.findAll()).allSatisfy(member -> assertThat(member.getPasswordHash()).startsWith("$2"));
        assertThat(members.findByUsername("student.left").orElseThrow().isActive()).isFalse();

        assertThat(items.count()).isEqualTo(SeedData.TITLES.size());
        assertThat(copies.count()).isEqualTo(
                SeedData.TITLES.stream().mapToLong(title -> title.barcodes().size()).sum());
        assertThat(copies.findAll()).extracting(Copy::getState).containsOnly(CopyState.AVAILABLE);
    }

    @Test
    void runningTheSeedAgainChangesNothing() {
        long membersBefore = members.count();
        long itemsBefore = items.count();
        long copiesBefore = copies.count();

        seedData.run(null);

        assertThat(members.count()).isEqualTo(membersBefore);
        assertThat(items.count()).isEqualTo(itemsBefore);
        assertThat(copies.count()).isEqualTo(copiesBefore);
    }

    @Test
    void theSeededLibrarianOpensTheDeskAndASeededStudentDoesNot() throws Exception {
        mvc.perform(get("/librarian/desk").session(signIn("librarian1"))).andExpect(status().isOk());
        mvc.perform(get("/librarian/desk").session(signIn("student1"))).andExpect(status().isForbidden());
    }

    private MockHttpSession signIn(String username) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin("/login").user(username).password(PASSWORD))
                .andExpect(authenticated().withUsername(username))
                .andReturn().getRequest().getSession(false);
    }
}

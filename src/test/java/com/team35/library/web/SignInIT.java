package com.team35.library.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/** LIB-38: sign-in and role-based access, through the real security filter chain and schema. */
@SpringBootTest
@AutoConfigureMockMvc
class SignInIT {

    @Autowired
    private MockMvc mvc;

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
}

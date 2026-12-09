package org.opengeoportal.security;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Pins down the web security behaviour (public and restricted paths, CSRF, form login through
 * {@code /login}, logout) so that framework upgrades can't change it unnoticed.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebSecurityConfigTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void staticResourcesArePublic() throws Exception {
        mockMvc.perform(get("/css/jquery-ui-ogpTheme.custom.css"))
                .andExpect(status().isOk());
    }

    @Test
    void restrictedPathsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/restricted/no-such-page"))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousLoginStatusIsNotAuthenticated() throws Exception {
        mockMvc.perform(get("/loginStatus"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false));
    }

    @Test
    void loginWithoutCsrfTokenIsRejected() throws Exception {
        mockMvc.perform(post("/login")
                        .param("username", "ogpuser")
                        .param("password", "pachyderm"))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginWithBadPasswordIsNotAuthenticated() throws Exception {
        mockMvc.perform(post("/login").with(csrf())
                        .param("username", "ogpuser")
                        .param("password", "wrong"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false))
                .andExpect(jsonPath("$.message").exists());
    }

    /**
     * {@link FormLoginService} sets the security context itself, so the login has to be saved to the
     * session for the next request to see it.
     */
    @Test
    void loginPersistsAcrossRequestsInTheSession() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/login").session(session).with(csrf())
                        .param("username", "ogpuser")
                        .param("password", "pachyderm"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.username").value("ogpuser"));

        mockMvc.perform(get("/loginStatus").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.username").value("ogpuser"));

        // Past the security filter, an unmapped path gives 404 instead of the anonymous 403.
        mockMvc.perform(get("/restricted/no-such-page").session(session))
                .andExpect(status().isNotFound());
    }

    /** Session fixation: a session id handed out before login must not become an authenticated one. */
    @Test
    void loginGivesTheSessionANewId() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String idBeforeLogin = session.getId();

        mockMvc.perform(post("/login").session(session).with(csrf())
                        .param("username", "ogpuser")
                        .param("password", "pachyderm"))
                .andExpect(jsonPath("$.authenticated").value(true));

        assertNotEquals(idBeforeLogin, session.getId());
    }

    @Test
    void logoutInvalidatesTheSessionAndRedirects() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(post("/login").session(session).with(csrf())
                        .param("username", "ogpuser")
                        .param("password", "pachyderm"))
                .andExpect(jsonPath("$.authenticated").value(true));

        mockMvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(redirectedUrl("/logoutResponse"));
        assertTrue(session.isInvalid());

        mockMvc.perform(get("/logoutResponse"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false));
    }
}

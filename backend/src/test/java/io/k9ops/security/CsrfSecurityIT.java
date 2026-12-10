package io.k9ops.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.integration.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;

class CsrfSecurityIT extends AbstractIntegrationTest {

    private static final String PASSWORD = "Csrf-Password-123";

    @Test
    void rejectsAMutationWithoutTheCsrfHeader() throws Exception {
        User user = createActiveUser("csrf", UserRole.VIEWER, PASSWORD);
        Cookie cookie = loginAs(user.email(), PASSWORD);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/logout").cookie(cookie))
                .andExpect(status().isForbidden())
                .andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("CSRF_REJECTED");
    }

    @Test
    void issuesAStrictSessionCookieAndSecurityHeaders() throws Exception {
        User user = createActiveUser("cookie", UserRole.VIEWER, PASSWORD);
        MvcResult result = login(user.email(), PASSWORD);
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).contains("HttpOnly").contains("SameSite=Strict").contains("Path=/");
        // The test profile is an explicit loopback development profile.
        assertThat(setCookie).doesNotContain("Secure");

        Cookie cookie = sessionCookie(result);
        MvcResult me = mockMvc.perform(get("/api/v1/auth/me").cookie(cookie))
                .andExpect(status().isOk()).andReturn();
        assertThat(me.getResponse().getHeader("Content-Security-Policy")).contains("frame-ancestors 'none'");
        assertThat(me.getResponse().getHeader("X-Frame-Options")).isEqualTo("DENY");
        assertThat(me.getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(me.getResponse().getHeader("Cache-Control")).contains("no-store");
    }

    @Test
    void unauthenticatedRequestsReturnAProblemDetail() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized()).andReturn();
        assertThat(result.getResponse().getContentType()).contains("application/problem+json");
        assertThat(result.getResponse().getContentAsString()).contains("AUTH_REQUIRED");
    }

    @Test
    void secureRequestsReceiveHsts() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf").secure(true))
                .andExpect(status().isOk()).andReturn();
        assertThat(result.getResponse().getHeader("Strict-Transport-Security"))
                .contains("max-age=31536000").contains("includeSubDomains");
    }

    @Test
    void csrfEndpointIsPublicAndReturnsAToken() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk()).andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("token");
    }
}

package io.k9ops.integration.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.integration.AbstractIntegrationTest;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class LoginIT extends AbstractIntegrationTest {

    private static final String PASSWORD = "Login-Password-123";

    @Test
    void authenticatesAUserAndIssuesASession() throws Exception {
        User user = createActiveUser("login", UserRole.VIEWER, PASSWORD);
        MvcResult result = login(user.email(), PASSWORD);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(result.getResponse().getContentAsString()).contains("\"state\":\"ACTIVE\"");
        assertThat(sessionCookie(result)).isNotNull();
        assertThat(auditCount(AuditAction.AUTH_LOGIN, "SUCCESS")).isGreaterThanOrEqualTo(1);
    }

    @Test
    void unknownEmailAndWrongPasswordProduceTheSameGenericFailure() throws Exception {
        User user = createActiveUser("enumeration", UserRole.VIEWER, PASSWORD);
        MvcResult unknown = login("missing-" + System.nanoTime() + "@k9ops.test", PASSWORD);
        MvcResult wrong = login(user.email(), "wrong-password-value");

        assertThat(unknown.getResponse().getStatus()).isEqualTo(401);
        assertThat(wrong.getResponse().getStatus()).isEqualTo(401);
        assertThat(unknown.getResponse().getContentAsString()).contains("\"code\":\"AUTH_INVALID_CREDENTIALS\"");
        assertThat(wrong.getResponse().getContentAsString()).contains("\"code\":\"AUTH_INVALID_CREDENTIALS\"");
        assertThat(unknown.getResponse().getContentAsString()).contains("\"detail\":\"Invalid email or password\"");
        assertThat(wrong.getResponse().getContentAsString()).contains("\"detail\":\"Invalid email or password\"");
    }

    @Test
    void refusesAnInactiveAccountGenerically() throws Exception {
        User user = createActiveUser("inactive", UserRole.VIEWER, PASSWORD);
        userRepository.update(user.withActive(false, Instant.now()));
        MvcResult result = login(user.email(), PASSWORD);
        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(result.getResponse().getContentAsString()).contains("AUTH_INVALID_CREDENTIALS");
    }

    @Test
    void throttlesAfterFiveFailuresForFifteenMinutes() throws Exception {
        User user = createActiveUser("throttle", UserRole.VIEWER, PASSWORD);
        for (int i = 0; i < 5; i++) {
            assertThat(login(user.email(), "wrong-password-value").getResponse().getStatus()).isEqualTo(401);
        }
        MvcResult locked = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("email", user.email(), "password", "wrong-password-value"))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("AUTH_THROTTLED"))
                .andReturn();
        assertThat(locked.getResponse().getHeader("Retry-After")).isNotNull();
    }
}

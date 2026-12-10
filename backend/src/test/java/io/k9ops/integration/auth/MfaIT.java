package io.k9ops.integration.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.domain.policy.SystemPolicy;
import io.k9ops.integration.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class MfaIT extends AbstractIntegrationTest {

    private static final String PASSWORD = "Mfa-Password-123";

    @AfterEach
    void restorePolicy() {
        SystemPolicy policy = policyRepository.find().orElseThrow();
        policyRepository.update(policy.withMfaRequired(false, null, Instant.now()));
    }

    @Test
    void enrollsAChallengeAndEnforcesRequiredMfaForPrivilegedAccounts() throws Exception {
        requireMfa(true);
        User admin = createActiveUser("mfa-admin", UserRole.ADMIN, PASSWORD);

        MvcResult login = login(admin.email(), PASSWORD);
        assertThat(login.getResponse().getStatus()).isEqualTo(202);
        assertThat(login.getResponse().getContentAsString()).contains("MFA_ENROLLMENT_REQUIRED");
        Cookie restricted = sessionCookie(login);

        MvcResult start = mockMvc.perform(post("/api/v1/auth/mfa/enroll/start")
                        .cookie(restricted).with(csrf()))
                .andExpect(status().isOk()).andReturn();
        JsonNode enrollment = objectMapper.readTree(start.getResponse().getContentAsString());
        String secret = enrollment.get("secret").asText();
        assertThat(enrollment.get("otpauthUri").asText()).startsWith("otpauth://totp/");

        String code = totpService.code(secret, Instant.now());
        MvcResult verified = mockMvc.perform(post("/api/v1/auth/mfa/enroll/verify")
                        .cookie(restricted).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isOk()).andReturn();
        assertThat(verified.getResponse().getContentAsString()).contains("\"state\":\"ACTIVE\"");
        Cookie active = sessionCookie(verified);
        mockMvc.perform(get("/api/v1/auth/me").cookie(active)).andExpect(status().isOk());
        assertThat(auditCount(AuditAction.MFA_ENROLLED, "SUCCESS")).isGreaterThanOrEqualTo(1);

        mockMvc.perform(post("/api/v1/auth/logout").cookie(active).with(csrf()))
                .andExpect(status().isNoContent());

        MvcResult challenged = login(admin.email(), PASSWORD);
        assertThat(challenged.getResponse().getStatus()).isEqualTo(202);
        assertThat(challenged.getResponse().getContentAsString()).contains("MFA_CHALLENGE_REQUIRED");
        Cookie challengeCookie = sessionCookie(challenged);

        // A password-only session awaiting MFA must not be able to change the password.
        mockMvc.perform(post("/api/v1/auth/password").cookie(challengeCookie).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", PASSWORD,
                                "newPassword", "Zebra-Harbor-Compass-999",
                                "confirmPassword", "Zebra-Harbor-Compass-999"))))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/auth/mfa/verify").cookie(challengeCookie).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("code", "000000"))))
                .andExpect(status().isUnauthorized());

        MvcResult challengedActive = mockMvc.perform(post("/api/v1/auth/mfa/verify")
                        .cookie(challengeCookie).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("code", totpService.code(secret, Instant.now())))))
                .andExpect(status().isOk()).andReturn();
        mockMvc.perform(get("/api/v1/auth/me").cookie(sessionCookie(challengedActive)))
                .andExpect(status().isOk());
    }

    @Test
    void privilegedAccountsWithoutEnrollmentStayRestrictedWhenMfaIsRequired() throws Exception {
        requireMfa(true);
        User operator = createActiveUser("mfa-operator", UserRole.OPERATOR, PASSWORD);
        MvcResult login = login(operator.email(), PASSWORD);
        assertThat(login.getResponse().getStatus()).isEqualTo(202);
        assertThat(login.getResponse().getContentAsString()).contains("MFA_ENROLLMENT_REQUIRED");
    }

    @Test
    void viewersAreNotForcedToEnrollButCanEnrollVoluntarily() throws Exception {
        requireMfa(true);
        User viewer = createActiveUser("mfa-viewer", UserRole.VIEWER, PASSWORD);
        MvcResult login = login(viewer.email(), PASSWORD);
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        assertThat(login.getResponse().getContentAsString()).contains("\"state\":\"ACTIVE\"");
        Cookie cookie = sessionCookie(login);

        MvcResult start = mockMvc.perform(post("/api/v1/auth/mfa/enroll/start").cookie(cookie).with(csrf()))
                .andExpect(status().isOk()).andReturn();
        String secret = objectMapper.readTree(start.getResponse().getContentAsString()).get("secret").asText();
        mockMvc.perform(post("/api/v1/auth/mfa/enroll/verify").cookie(cookie).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("code", totpService.code(secret, Instant.now())))))
                .andExpect(status().isOk());
    }

    private void requireMfa(boolean required) {
        SystemPolicy policy = policyRepository.find().orElseThrow();
        policyRepository.update(policy.withMfaRequired(required, null, Instant.now()));
    }
}

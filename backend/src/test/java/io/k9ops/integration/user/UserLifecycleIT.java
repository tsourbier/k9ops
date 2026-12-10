package io.k9ops.integration.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.integration.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class UserLifecycleIT extends AbstractIntegrationTest {

    @Test
    void createsAUserWithAOneTimePasswordAndCompletesTheLifecycle() throws Exception {
        Cookie admin = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        String email = "lifecycle-" + UUID.randomUUID().toString().substring(0, 8) + "@k9ops.test";

        MvcResult created = mockMvc.perform(post("/api/v1/admin/users").cookie(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email, "displayName", "Lifecycle", "role", "OPERATOR"))))
                .andExpect(status().isCreated()).andReturn();
        JsonNode createdBody = objectMapper.readTree(created.getResponse().getContentAsString());
        String temporaryPassword = createdBody.get("temporaryPassword").asText();
        String userId = createdBody.get("user").get("id").asText();
        assertThat(temporaryPassword).hasSize(24);

        MvcResult firstLogin = login(email, temporaryPassword);
        assertThat(firstLogin.getResponse().getStatus()).isEqualTo(202);
        assertThat(firstLogin.getResponse().getContentAsString()).contains("PASSWORD_CHANGE_REQUIRED");
        Cookie restricted = sessionCookie(firstLogin);

        MvcResult changed = mockMvc.perform(post("/api/v1/auth/password").cookie(restricted).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", temporaryPassword,
                                "newPassword", "Zebra-Harbor-Compass-456",
                                "confirmPassword", "Zebra-Harbor-Compass-456"))))
                .andExpect(status().isOk()).andReturn();
        assertThat(changed.getResponse().getContentAsString()).contains("\"state\":\"ACTIVE\"");

        assertThat(login(email, "Zebra-Harbor-Compass-456").getResponse().getStatus()).isEqualTo(200);

        MvcResult duplicate = mockMvc.perform(post("/api/v1/admin/users").cookie(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email.toUpperCase(), "displayName", "Duplicate", "role", "VIEWER"))))
                .andExpect(status().isConflict()).andReturn();
        assertThat(duplicate.getResponse().getContentAsString()).contains("USER_EMAIL_CONFLICT");

        mockMvc.perform(post("/api/v1/admin/users/" + userId + "/deactivate").cookie(admin).with(csrf()))
                .andExpect(status().isOk());
        assertThat(login(email, "Zebra-Harbor-Compass-456").getResponse().getStatus()).isEqualTo(401);

        mockMvc.perform(post("/api/v1/admin/users/" + userId + "/reactivate").cookie(admin).with(csrf()))
                .andExpect(status().isOk());
        assertThat(login(email, "Zebra-Harbor-Compass-456").getResponse().getStatus()).isEqualTo(200);

        MvcResult reset = mockMvc.perform(post("/api/v1/admin/users/" + userId + "/password-reset")
                        .cookie(admin).with(csrf()))
                .andExpect(status().isOk()).andReturn();
        JsonNode resetBody = objectMapper.readTree(reset.getResponse().getContentAsString());
        String newTemporary = resetBody.get("temporaryPassword").asText();
        assertThat(login(email, "Zebra-Harbor-Compass-456").getResponse().getStatus()).isEqualTo(401);
        assertThat(login(email, newTemporary).getResponse().getStatus()).isEqualTo(202);

        JsonNode currentUser = objectMapper.readTree(mockMvc.perform(
                get("/api/v1/admin/users/" + userId).cookie(admin)).andReturn().getResponse().getContentAsString());
        MvcResult updated = mockMvc.perform(patch("/api/v1/admin/users/" + userId).cookie(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "displayName", "Renamed", "role", "VIEWER",
                                "version", currentUser.get("version").asInt()))))
                .andExpect(status().isOk()).andReturn();
        assertThat(updated.getResponse().getContentAsString()).contains("VIEWER");

        mockMvc.perform(delete("/api/v1/admin/users/" + userId).cookie(admin).with(csrf()))
                .andExpect(status().isMethodNotAllowed());

        assertThat(auditCount(AuditAction.USER_CREATED, "SUCCESS")).isGreaterThanOrEqualTo(1);
        assertThat(auditCount(AuditAction.USER_DEACTIVATED, "SUCCESS")).isGreaterThanOrEqualTo(1);
        assertThat(auditCount(AuditAction.USER_REACTIVATED, "SUCCESS")).isGreaterThanOrEqualTo(1);
        assertThat(auditCount(AuditAction.USER_PASSWORD_RESET, "SUCCESS")).isGreaterThanOrEqualTo(1);
        assertThat(auditCount(AuditAction.USER_ROLE_CHANGED, "SUCCESS")).isGreaterThanOrEqualTo(1);
    }

    @Test
    void rejectsAnInvalidEmailAndNoSelfRegistrationExists() throws Exception {
        Cookie admin = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        MvcResult invalid = mockMvc.perform(post("/api/v1/admin/users").cookie(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "not-an-email", "displayName", "Invalid", "role", "VIEWER"))))
                .andReturn();
        org.assertj.core.api.Assertions.assertThat(invalid.getResponse().getStatus()).isEqualTo(422);
        mockMvc.perform(post("/api/v1/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void pagesAndFiltersTheUserList() throws Exception {
        Cookie admin = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        mockMvc.perform(get("/api/v1/admin/users").cookie(admin)
                        .param("page", "0").param("size", "5")
                        .param("role", "VIEWER").param("active", "true").param("sort", "displayName"))
                .andExpect(status().isOk());
    }
}

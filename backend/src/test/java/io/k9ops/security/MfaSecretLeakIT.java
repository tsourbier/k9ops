package io.k9ops.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.integration.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class MfaSecretLeakIT extends AbstractIntegrationTest {

    @Test
    void theTotpSeedNeverAppearsInTheDatabaseOrAuditTrail() throws Exception {
        User viewer = createActiveUser("leak", UserRole.VIEWER, "Leak-Password-123");
        Cookie cookie = loginAs(viewer.email(), "Leak-Password-123");

        MvcResult start = mockMvc.perform(post("/api/v1/auth/mfa/enroll/start").cookie(cookie).with(csrf()))
                .andExpect(status().isOk()).andReturn();
        String secret = objectMapper.readTree(start.getResponse().getContentAsString()).get("secret").asText();
        mockMvc.perform(post("/api/v1/auth/mfa/enroll/verify").cookie(cookie).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("code", totpService.code(secret, Instant.now())))))
                .andExpect(status().isOk());

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT details_json::text AS details FROM audit_events");
        assertThat(rows).allSatisfy(row -> assertThat(String.valueOf(row.get("details")))
                .doesNotContain(secret));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT mfa_secret_ref FROM users WHERE id = ?", String.class, viewer.id()))
                .doesNotContain(secret)
                .startsWith("local://");
    }
}

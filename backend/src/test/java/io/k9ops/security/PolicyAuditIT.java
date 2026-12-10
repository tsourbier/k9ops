package io.k9ops.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import io.k9ops.domain.policy.SystemPolicy;
import io.k9ops.integration.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class PolicyAuditIT extends AbstractIntegrationTest {

    @Test
    void singleOperatorTogglesAreHighSeverityAndRedacted() throws Exception {
        Cookie admin = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        SystemPolicy policy = policyRepository.find().orElseThrow();

        MvcResult enabled = mockMvc.perform(post("/api/v1/admin/settings/single-operator-mode")
                        .cookie(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "enabled", true, "confirmation", "ENABLE SINGLE-OPERATOR MODE",
                                "version", policy.version()))))
                .andExpect(status().isOk()).andReturn();
        JsonNode body = objectMapper.readTree(enabled.getResponse().getContentAsString());
        MvcResult disabled = mockMvc.perform(post("/api/v1/admin/settings/single-operator-mode")
                        .cookie(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "enabled", false, "version", body.get("version").asInt()))))
                .andExpect(status().isOk()).andReturn();
        assertThat(disabled.getResponse().getContentAsString()).contains("\"singleOperatorMode\":false");

        Long high = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM audit_events WHERE action = 'POLICY_CHANGED' AND severity = 'HIGH'
                """, Long.class);
        assertThat(high).isGreaterThanOrEqualTo(2L);
        String details = jdbcTemplate.queryForObject("""
                SELECT details_json::text FROM audit_events WHERE action = 'POLICY_CHANGED'
                ORDER BY occurred_at DESC LIMIT 1
                """, String.class);
        assertThat(details).contains("previous").contains("updated").contains("singleOperatorMode");
        assertThat(details).doesNotContain("password");
    }

    @Test
    void nonAdministratorsCannotChangePolicyAndAreAudited() throws Exception {
        io.k9ops.domain.identity.User operator = createActiveUser("policy-operator",
                io.k9ops.domain.identity.UserRole.OPERATOR, "Policy-Password-123");
        Cookie cookie = loginAs(operator.email(), "Policy-Password-123");
        mockMvc.perform(post("/api/v1/admin/settings/single-operator-mode").cookie(cookie).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("enabled", false, "version", 0))))
                .andExpect(status().isForbidden());
        assertThat(auditCount(io.k9ops.domain.audit.AuditAction.AUTHZ_DENIED, "DENIED"))
                .isGreaterThanOrEqualTo(1L);
    }
}

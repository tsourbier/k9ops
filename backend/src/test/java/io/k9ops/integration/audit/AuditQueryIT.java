package io.k9ops.integration.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.integration.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;

class AuditQueryIT extends AbstractIntegrationTest {

    @Test
    void filtersPagesAndReturnsRedactedCorrelationLinkedEvents() throws Exception {
        Cookie admin = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        login("missing-" + System.nanoTime() + "@k9ops.test", "irrelevant-password");

        JsonNode page = objectMapper.readTree(mockMvc.perform(get("/api/v1/admin/audit-events")
                        .cookie(admin)
                        .param("action", AuditAction.AUTH_FAILED.name())
                        .param("severity", "WARNING")
                        .param("size", "1")
                        .param("page", "0"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(page.get("items").size()).isEqualTo(1);
        JsonNode event = page.get("items").get(0);
        assertThat(event.get("action").asText()).isEqualTo("AUTH_FAILED");
        assertThat(event.get("actorType").asText()).isEqualTo("UNAUTHENTICATED");
        assertThat(event.get("correlationId").asText()).isNotBlank();
        assertThat(event.get("details").toString()).doesNotContain("irrelevant-password");

        JsonNode byOutcome = objectMapper.readTree(mockMvc.perform(get("/api/v1/admin/audit-events")
                        .cookie(admin).param("outcome", "DENIED"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(byOutcome.get("page").asInt()).isZero();
    }

    @Test
    void nonAdministratorsCannotReadTheAuditTrail() throws Exception {
        io.k9ops.domain.identity.User viewer = createActiveUser("audit-viewer",
                io.k9ops.domain.identity.UserRole.VIEWER, "Audit-Password-123");
        Cookie cookie = loginAs(viewer.email(), "Audit-Password-123");
        mockMvc.perform(get("/api/v1/admin/audit-events").cookie(cookie))
                .andExpect(status().isForbidden());
    }
}

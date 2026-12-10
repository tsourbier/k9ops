package io.k9ops.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

class HealthIT extends AbstractIntegrationTest {

    @Test
    void livenessAndReadinessArePublicAndRevealNoSensitiveDetails() throws Exception {
        MvcResult liveness = mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk()).andReturn();
        MvcResult readiness = mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk()).andReturn();

        assertThat(liveness.getResponse().getContentAsString()).contains("\"status\":\"UP\"");
        assertThat(readiness.getResponse().getContentAsString()).contains("\"status\":\"UP\"");
        assertThat(readiness.getResponse().getContentAsString())
                .doesNotContain("admin@k9ops.test")
                .doesNotContain("password")
                .doesNotContain("jdbc:postgresql");
    }
}

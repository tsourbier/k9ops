package io.k9ops.integration.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.k9ops.domain.identity.User;
import io.k9ops.integration.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class SelfChangeIT extends AbstractIntegrationTest {

    @Test
    void anAdministratorCannotChangeTheirOwnRole() throws Exception {
        Cookie admin = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        User current = userRepository.findByEmail(ADMIN_EMAIL).orElseThrow();
        mockMvc.perform(patch("/api/v1/admin/users/" + current.id()).cookie(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "role", "VIEWER", "version", current.version()))))
                .andExpect(status().isForbidden());
    }

    @Test
    void anAdministratorCannotReactivateTheirOwnAccount() throws Exception {
        Cookie admin = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        User current = userRepository.findByEmail(ADMIN_EMAIL).orElseThrow();
        mockMvc.perform(post("/api/v1/admin/users/" + current.id() + "/reactivate")
                        .cookie(admin).with(csrf()))
                .andExpect(status().isForbidden());
    }
}

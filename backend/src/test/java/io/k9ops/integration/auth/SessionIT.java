package io.k9ops.integration.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.k9ops.application.auth.SessionService;
import io.k9ops.domain.identity.RevokeReason;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.integration.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class SessionIT extends AbstractIntegrationTest {

    private static final String PASSWORD = "Session-Password-123";

    @Autowired
    SessionService sessionService;

    @Test
    void resolvesTheSessionAndLogoutRevokesIt() throws Exception {
        User user = createActiveUser("session", UserRole.VIEWER, PASSWORD);
        Cookie cookie = loginAs(user.email(), PASSWORD);
        mockMvc.perform(get("/api/v1/auth/me").cookie(cookie))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/logout").cookie(cookie).with(csrf()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/auth/me").cookie(cookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anExpiredSessionIsRejectedAndPurged() throws Exception {
        User user = createActiveUser("expiry", UserRole.VIEWER, PASSWORD);
        Cookie cookie = loginAs(user.email(), PASSWORD);
        jdbcTemplate.update("""
                UPDATE user_sessions SET idle_expires_at = now() - interval '1 minute',
                    absolute_expires_at = now() - interval '1 minute'
                WHERE user_id = ?
                """, user.id());
        mockMvc.perform(get("/api/v1/auth/me").cookie(cookie))
                .andExpect(status().isUnauthorized());
        sessionService.purgeExpiredOrRevoked(Duration.ZERO);
        Long remaining = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM user_sessions WHERE user_id = ?", Long.class, user.id());
        assertThat(remaining).isZero();
    }

    @Test
    void passwordChangeRotatesTheSessionAndRevokesOtherSessions() throws Exception {
        User user = createActiveUser("rotate", UserRole.VIEWER, PASSWORD);
        Cookie first = loginAs(user.email(), PASSWORD);
        Cookie second = loginAs(user.email(), PASSWORD);

        MvcResult changed = mockMvc.perform(post("/api/v1/auth/password").cookie(first).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", PASSWORD,
                                "newPassword", "Zebra-Harbor-Compass-456",
                                "confirmPassword", "Zebra-Harbor-Compass-456"))))
                .andExpect(status().isOk())
                .andReturn();
        Cookie rotated = sessionCookie(changed);
        assertThat(rotated).isNotNull();

        mockMvc.perform(get("/api/v1/auth/me").cookie(first)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/auth/me").cookie(second)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/auth/me").cookie(rotated)).andExpect(status().isOk());
    }

    @Test
    void deactivationRevokesExistingSessions() throws Exception {
        User user = createActiveUser("deactivated-session", UserRole.VIEWER, PASSWORD);
        Cookie cookie = loginAs(user.email(), PASSWORD);
        jdbcTemplate.update("UPDATE users SET active = FALSE WHERE id = ?", user.id());
        mockMvc.perform(get("/api/v1/auth/me").cookie(cookie)).andExpect(status().isUnauthorized());
        assertThat(jdbcTemplate.queryForObject("""
                SELECT count(*) FROM user_sessions WHERE user_id = ? AND revoke_reason = 'SECURITY'
                """, Long.class, user.id())).isGreaterThanOrEqualTo(1L);
    }
}

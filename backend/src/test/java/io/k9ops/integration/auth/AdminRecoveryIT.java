package io.k9ops.integration.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.k9ops.application.user.RecoveryService;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.identity.RevokeReason;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.integration.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class AdminRecoveryIT extends AbstractIntegrationTest {

    private static final String PASSWORD = "Recovery-Password-123";

    @Autowired
    RecoveryService recoveryService;

    @Test
    void cliPasswordResetIssuesATemporaryPasswordAndRevokesSessions() throws Exception {
        User user = createActiveUser("recovery-password", UserRole.OPERATOR, PASSWORD);
        loginAs(user.email(), PASSWORD);
        String temporary = recoveryService.resetPassword(user.id());

        User updated = userRepository.findById(user.id()).orElseThrow();
        assertThat(updated.mustChangePassword()).isTrue();
        assertThat(passwordHasher.matches(temporary, updated.passwordHash())).isTrue();
        assertThat(jdbcTemplate.queryForObject("""
                SELECT count(*) FROM user_sessions WHERE user_id = ? AND revoke_reason = ?
                """, Long.class, user.id(), RevokeReason.PASSWORD_RESET.name())).isGreaterThanOrEqualTo(1L);
        assertThat(auditCount(AuditAction.USER_PASSWORD_RESET, "SUCCESS")).isGreaterThanOrEqualTo(1);

        assertThat(login(user.email(), PASSWORD).getResponse().getStatus()).isEqualTo(401);
        assertThat(login(user.email(), temporary).getResponse().getStatus()).isEqualTo(202);
    }

    @Test
    void cliMfaResetClearsTheEnrollmentAndRevokesSessions() throws Exception {
        User user = createActiveUser("recovery-mfa", UserRole.ADMIN, PASSWORD);
        String reference = "users/" + user.id() + "/mfa/totp";
        User enrolled = user.withMfaEnrolled(reference, java.time.Instant.now());
        userRepository.update(enrolled);
        loginAs(user.email(), PASSWORD);

        recoveryService.resetMfa(user.id());

        User cleared = userRepository.findById(user.id()).orElseThrow();
        assertThat(cleared.mfaEnabled()).isFalse();
        assertThat(cleared.mfaSecretRef()).isNull();
        assertThat(cleared.mfaEnrolledAt()).isNull();
        assertThat(jdbcTemplate.queryForObject("""
                SELECT count(*) FROM user_sessions WHERE user_id = ? AND revoke_reason = 'MFA_RESET'
                """, Long.class, user.id())).isGreaterThanOrEqualTo(1L);
        assertThat(auditCount(AuditAction.USER_MFA_RESET, "SUCCESS")).isGreaterThanOrEqualTo(1);
    }

    @Test
    void cliUnlockClearsThrottlingAndIsAudited() throws Exception {
        User user = createActiveUser("recovery-unlock", UserRole.VIEWER, PASSWORD);
        for (int i = 0; i < 5; i++) {
            login(user.email(), "wrong-password-value");
        }
        assertThat(login(user.email(), PASSWORD).getResponse().getStatus()).isEqualTo(429);

        recoveryService.unlock(user.email());
        assertThat(login(user.email(), PASSWORD).getResponse().getStatus()).isEqualTo(200);
        assertThat(auditCount(AuditAction.USER_UNLOCKED, "SUCCESS")).isGreaterThanOrEqualTo(1);
    }

    @Test
    void administratorCanResetMfaOverHttp() throws Exception {
        Cookie admin = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        User target = createActiveUser("http-mfa-reset", UserRole.VIEWER, PASSWORD);
        userRepository.update(target.withMfaEnrolled("users/" + target.id() + "/mfa/totp", java.time.Instant.now()));

        mockMvc.perform(post("/api/v1/admin/users/" + target.id() + "/mfa-reset")
                        .cookie(admin).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(userRepository.findById(target.id()).orElseThrow().mfaEnabled()).isFalse();
    }

    @Test
    void recoveryForAnUnknownUserIsRejected() {
        org.junit.jupiter.api.Assertions.assertThrows(DomainException.class,
                () -> recoveryService.resetPassword(java.util.UUID.randomUUID()));
    }
}

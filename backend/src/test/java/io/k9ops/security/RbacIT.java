package io.k9ops.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.integration.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;

class RbacIT extends AbstractIntegrationTest {

    private static final String PASSWORD = "Rbac-Password-123";

    @Test
    void administratorsCanReadUserAdministration() throws Exception {
        Cookie admin = loginAs(ADMIN_EMAIL, ADMIN_PASSWORD);
        mockMvc.perform(get("/api/v1/admin/users").cookie(admin)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/settings").cookie(admin)).andExpect(status().isOk());
    }

    @Test
    void operatorsAndViewersAreDeniedAdminSurfacesAndAudited() throws Exception {
        User operator = createActiveUser("operator", UserRole.OPERATOR, PASSWORD);
        User viewer = createActiveUser("viewer", UserRole.VIEWER, PASSWORD);
        Cookie operatorCookie = loginAs(operator.email(), PASSWORD);
        Cookie viewerCookie = loginAs(viewer.email(), PASSWORD);

        long before = auditCount(AuditAction.AUTHZ_DENIED, "DENIED");

        mockMvc.perform(get("/api/v1/admin/users").cookie(operatorCookie))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/settings").cookie(viewerCookie))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/audit-events").cookie(viewerCookie))
                .andExpect(status().isForbidden());

        assertThat(auditCount(AuditAction.AUTHZ_DENIED, "DENIED")).isGreaterThanOrEqualTo(before + 3);
    }

    @Test
    void unauthenticatedAdminAccessIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users")).andExpect(status().isUnauthorized());
    }
}

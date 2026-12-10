package io.k9ops.security;

import static org.assertj.core.api.Assertions.assertThat;

import io.k9ops.application.audit.AuditService;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.audit.AuditActor;
import io.k9ops.domain.audit.AuditEvent;
import io.k9ops.integration.AbstractIntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AuditRedactionIT extends AbstractIntegrationTest {

    @Autowired
    AuditService auditService;

    @Test
    void credentialsAndTokensNeverReachTheAuditTable() {
        auditService.success(AuditActor.system(), AuditAction.SECRET_ACCESSED, "USER", "target",
                Map.of("password", "hunter2",
                        "temporaryPassword", "Temp-Value-123",
                        "sessionToken", "raw-token-value",
                        "nested", Map.of("mfaSecret", "JBSWY3DPEHPK3PXP", "purpose", "MFA_ENROLL")));

        String details = jdbcTemplate.queryForObject("""
                SELECT details_json::text FROM audit_events WHERE action = 'SECRET_ACCESSED'
                ORDER BY occurred_at DESC LIMIT 1
                """, String.class);
        assertThat(details).contains("[REDACTED]").contains("MFA_ENROLL");
        assertThat(details).doesNotContain("hunter2")
                .doesNotContain("Temp-Value-123")
                .doesNotContain("raw-token-value")
                .doesNotContain("JBSWY3DPEHPK3PXP");
    }
}

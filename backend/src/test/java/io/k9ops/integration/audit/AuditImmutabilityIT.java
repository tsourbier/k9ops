package io.k9ops.integration.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.k9ops.domain.audit.AuditAction;
import io.k9ops.integration.AbstractIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

class AuditImmutabilityIT extends AbstractIntegrationTest {

    @Test
    void updatesAndOrdinaryDeletesAreRejectedForTheApplicationRole() {
        UUID id = jdbcTemplate.queryForObject("""
                SELECT id FROM audit_events WHERE action = 'INSTALL_COMPLETED' LIMIT 1
                """, UUID.class);
        assertThat(id).isNotNull();

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE audit_events SET action = 'AUTH_LOGIN' WHERE id = ?", id))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM audit_events WHERE id = ?", id))
                .isInstanceOf(DataAccessException.class);

        String action = jdbcTemplate.queryForObject(
                "SELECT action FROM audit_events WHERE id = ?", String.class, id);
        assertThat(action).isEqualTo(AuditAction.INSTALL_COMPLETED.name());
    }
}

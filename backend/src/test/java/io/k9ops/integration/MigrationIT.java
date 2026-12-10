package io.k9ops.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.k9ops.domain.shared.UuidV7;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Fresh-database migration, constraint, immutability and upgrade checks. */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class MigrationIT {

    @Container
    @SuppressWarnings("resource")
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("k9ops").withUsername("k9ops").withPassword("k9ops");

    static final java.nio.file.Path KEY = MigrationSupport.keyFile();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("k9ops.secrets.provider", () -> "local");
        registry.add("k9ops.secrets.local.key-file", KEY::toString);
        registry.add("k9ops.secrets.local.directory", () -> KEY.getParent().toString());
        registry.add("k9ops.security.cookie-secure", () -> "false");
        registry.add("k9ops.security.allow-insecure-cookies", () -> "true");
        registry.add("server.address", () -> "127.0.0.1");
    }

    @Autowired Flyway flyway;
    @Autowired JdbcTemplate jdbcTemplate;

    @Test
    void appliesEveryMigrationAndPreservesDataOnRepeatedMigration() {
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("4");
        Integer applied = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM flyway_schema_history WHERE success = TRUE", Integer.class);
        assertThat(applied).isEqualTo(4);

        UUID userId = UuidV7.generate();
        java.time.OffsetDateTime now = java.time.OffsetDateTime.now();
        jdbcTemplate.update("""
                INSERT INTO users (id, email, display_name, password_hash, role, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'ADMIN', ?, ?)
                """, userId, "upgrade@k9ops.test", "Upgrade", "$argon2id$v=19$m=19456,t=2,p=1$abc$def",
                now, now);
        jdbcTemplate.update("""
                INSERT INTO system_settings (id, installation_completed_at, updated_at)
                VALUES (1, ?, ?)
                """, now, now);
        jdbcTemplate.update("""
                INSERT INTO audit_events (id, occurred_at, correlation_id, actor_type, action, severity,
                    outcome, single_operator_override)
                VALUES (?, ?, 'corr-upgrade', 'SYSTEM', 'INSTALL_COMPLETED', 'INFO', 'SUCCESS', FALSE)
                """, UuidV7.generate(), now);

        long usersBefore = jdbcTemplate.queryForObject("SELECT count(*) FROM users", Long.class);
        long settingsBefore = jdbcTemplate.queryForObject("SELECT count(*) FROM system_settings", Long.class);
        long auditBefore = jdbcTemplate.queryForObject("SELECT count(*) FROM audit_events", Long.class);

        flyway.migrate();

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM users", Long.class)).isEqualTo(usersBefore);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM system_settings", Long.class)).isEqualTo(settingsBefore);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM audit_events", Long.class)).isEqualTo(auditBefore);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM users WHERE email = 'upgrade@k9ops.test'", Long.class)).isEqualTo(1L);
    }

    @Test
    void rejectsNonArgon2idPasswordHashes() {
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO users (id, email, display_name, password_hash, role, created_at, updated_at)
                VALUES (?, 'plain@k9ops.test', 'Plain', 'not-a-hash', 'VIEWER', now(), now())
                """, UuidV7.generate())).isInstanceOf(DataAccessException.class);
    }

    @Test
    void auditTrailRejectsUpdatesAndDeletes() {
        UUID eventId = UuidV7.generate();
        jdbcTemplate.update("""
                INSERT INTO audit_events (id, occurred_at, correlation_id, actor_type, action, severity,
                    outcome, single_operator_override)
                VALUES (?, now(), 'corr-immutable', 'SYSTEM', 'INSTALL_COMPLETED', 'INFO', 'SUCCESS', FALSE)
                """, eventId);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE audit_events SET action = 'AUTH_LOGIN' WHERE id = ?", eventId))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM audit_events WHERE id = ?", eventId))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void loginAttemptsHaveNoUserForeignKey() {
        jdbcTemplate.update("""
                INSERT INTO login_attempts (id, subject_hash, source_hash, occurred_at, successful)
                VALUES (?, repeat('a', 64), repeat('b', 64), now(), FALSE)
                """, UuidV7.generate());
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM login_attempts", Long.class))
                .isEqualTo(1L);
    }
}

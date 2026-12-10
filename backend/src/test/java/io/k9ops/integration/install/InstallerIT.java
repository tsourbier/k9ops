package io.k9ops.integration.install;

import static org.assertj.core.api.Assertions.assertThat;

import io.k9ops.application.install.InstallationService;
import io.k9ops.application.port.PolicyRepository;
import io.k9ops.application.port.UserRepository;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.SecureRandom;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Installer success, refusal, concurrency and persistence on a fresh database. */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class InstallerIT {

    @Container
    @SuppressWarnings("resource")
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("k9ops").withUsername("k9ops").withPassword("k9ops");

    static final Path SECRETS = InstallerSupport.secretsDirectory();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("k9ops.secrets.provider", () -> "local");
        registry.add("k9ops.secrets.local.key-file", () -> SECRETS.resolve("local.key").toString());
        registry.add("k9ops.secrets.local.directory", SECRETS::toString);
        registry.add("k9ops.security.cookie-secure", () -> "false");
        registry.add("k9ops.security.allow-insecure-cookies", () -> "true");
        registry.add("server.address", () -> "127.0.0.1");
    }

    @Autowired InstallationService installationService;
    @Autowired UserRepository userRepository;
    @Autowired PolicyRepository policyRepository;
    @Autowired JdbcTemplate jdbcTemplate;

    @Test
    void installsExactlyOnceUnderConcurrencyAndPersistsTheBootstrapData() throws Exception {
        assertThat(installationService.isInstalled()).isFalse();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger refusals = new AtomicInteger();
        Future<?> first = executor.submit(() -> attempt(start, "first@k9ops.test", successes, refusals));
        Future<?> second = executor.submit(() -> attempt(start, "second@k9ops.test", successes, refusals));
        start.countDown();
        first.get(30, TimeUnit.SECONDS);
        second.get(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(successes.get()).isEqualTo(1);
        assertThat(refusals.get()).isEqualTo(1);
        assertThat(userRepository.countActiveAdmins()).isEqualTo(1);
        assertThat(policyRepository.find()).isPresent();
        assertThat(policyRepository.find().orElseThrow().installationCompletedAt()).isNotNull();
        assertThat(policyRepository.find().orElseThrow().singleOperatorMode()).isFalse();
        assertThat(policyRepository.find().orElseThrow().mfaRequiredForPrivilegedRoles()).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM herds WHERE slug = 'k9ops-self' AND is_system_managed = TRUE",
                Long.class)).isEqualTo(1L);
        assertThat(jdbcTemplate.queryForObject("""
                SELECT count(*) FROM herd_environments e JOIN herds h ON h.id = e.herd_id
                WHERE h.slug = 'k9ops-self' AND e.slug = 'production' AND e.kind = 'PRODUCTION'
                """, Long.class)).isEqualTo(1L);
        assertThat(auditCount(AuditAction.INSTALL_COMPLETED)).isEqualTo(1L);
        assertThat(auditCount(AuditAction.INSTALL_REFUSED)).isEqualTo(1L);

        // The CLI checks installation state before prompting for credentials.
        assertThat(installationService.refuseIfInstalled()).isTrue();
        assertThat(auditCount(AuditAction.INSTALL_REFUSED)).isEqualTo(2L);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM users WHERE role = 'ADMIN'", Long.class)).isEqualTo(1L);
    }

    private void attempt(CountDownLatch start, String email, AtomicInteger successes, AtomicInteger refusals) {
        try {
            start.await();
            installationService.install(email, "Administrator", "Correct-Horse-Battery-9");
            successes.incrementAndGet();
        } catch (DomainException e) {
            if (ErrorCodes.INSTALL_ALREADY_COMPLETE.equals(e.code())) {
                refusals.incrementAndGet();
            } else {
                throw e;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private long auditCount(AuditAction action) {
        Long count = jdbcTemplate.queryForObject("SELECT count(*) FROM audit_events WHERE action = ?",
                Long.class, action.name());
        return count == null ? 0L : count;
    }
}

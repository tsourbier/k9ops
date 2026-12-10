package io.k9ops.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.k9ops.adapters.security.TotpService;
import io.k9ops.application.install.InstallationService;
import io.k9ops.application.port.PasswordHasher;
import io.k9ops.application.port.PolicyRepository;
import io.k9ops.application.port.UserRepository;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.domain.policy.SystemPolicy;
import io.k9ops.domain.shared.UuidV7;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Shared PostgreSQL-backed context. The installation is created once and tests
 * use unique identities so they do not depend on execution order.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    public static final String ADMIN_EMAIL = "admin@k9ops.test";
    public static final String ADMIN_PASSWORD = "Correct-Horse-Battery-9";

    /** Singleton container shared by every integration class in the JVM. */
    @SuppressWarnings("resource")
    protected static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("k9ops")
                    .withUsername("k9ops")
                    .withPassword("k9ops");

    static {
        POSTGRES.start();
    }

    protected static final Path SECRETS_DIR;
    protected static final Path KEY_FILE;

    static {
        try {
            SECRETS_DIR = Files.createTempDirectory("k9ops-test-secrets");
            KEY_FILE = SECRETS_DIR.resolve("local.key");
            byte[] key = new byte[32];
            new SecureRandom().nextBytes(key);
            Files.write(KEY_FILE, key);
            Files.setPosixFilePermissions(KEY_FILE,
                    Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("k9ops.secrets.provider", () -> "local");
        registry.add("k9ops.secrets.local.key-file", KEY_FILE::toString);
        registry.add("k9ops.secrets.local.directory", SECRETS_DIR::toString);
        registry.add("k9ops.security.cookie-secure", () -> "false");
        registry.add("k9ops.security.allow-insecure-cookies", () -> "true");
        registry.add("server.address", () -> "127.0.0.1");
    }

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected ObjectMapper objectMapper;
    @Autowired
    protected InstallationService installationService;
    @Autowired
    protected PolicyRepository policyRepository;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected PasswordHasher passwordHasher;
    @Autowired
    protected JdbcTemplate jdbcTemplate;
    @Autowired
    protected TotpService totpService;

    @BeforeEach
    void ensureInstalledAndResetPolicy() {
        if (!installationService.isInstalled()) {
            installationService.install(ADMIN_EMAIL, "K9Ops Admin", ADMIN_PASSWORD);
        }
        SystemPolicy policy = policyRepository.find().orElseThrow();
        if (policy.mfaRequiredForPrivilegedRoles() || policy.singleOperatorMode()) {
            SystemPolicy updated = policy.withMfaRequired(false, null, Instant.now());
            if (updated.singleOperatorMode()) {
                updated = updated.withSingleOperatorMode(false, null, Instant.now());
            }
            policyRepository.update(updated);
        }
    }

    protected User createActiveUser(String prefix, UserRole role, String password) {
        Instant now = Instant.now();
        String email = prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@k9ops.test";
        User user = new User(UuidV7.generate(), email, prefix, passwordHasher.hash(password), role,
                false, null, null, null, false, now, true, now, now, 0);
        userRepository.insert(user);
        return user;
    }

    private static final java.util.concurrent.atomic.AtomicInteger LOGIN_SOURCE = new java.util.concurrent.atomic.AtomicInteger(1);

    protected MvcResult login(String email, String password) throws Exception {
        String source = "10.10." + (LOGIN_SOURCE.getAndIncrement() % 250) + "." + (LOGIN_SOURCE.get() % 250);
        return mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .with(request -> {
                            request.setRemoteAddr(source);
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andReturn();
    }

    protected Cookie sessionCookie(MvcResult result) {
        String header = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        if (header == null) {
            return null;
        }
        String first = header.split(";")[0];
        int equals = first.indexOf('=');
        return new Cookie(first.substring(0, equals), first.substring(equals + 1));
    }

    protected Cookie loginAs(String email, String password) throws Exception {
        MvcResult result = login(email, password);
        return sessionCookie(result);
    }

    protected long auditCount(AuditAction action) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM audit_events WHERE action = ?", Long.class, action.name());
        return count == null ? 0L : count;
    }

    protected long auditCount(AuditAction action, String outcome) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM audit_events WHERE action = ? AND outcome = ?", Long.class,
                action.name(), outcome);
        return count == null ? 0L : count;
    }
}

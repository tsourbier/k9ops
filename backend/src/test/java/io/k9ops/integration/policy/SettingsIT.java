package io.k9ops.integration.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import io.k9ops.application.install.InstallationService;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.domain.policy.SystemPolicy;
import io.k9ops.domain.shared.UuidV7;
import io.k9ops.application.port.PasswordHasher;
import io.k9ops.application.port.PolicyRepository;
import io.k9ops.application.port.UserRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Fresh installation: default policy, validation, optimistic locking and single-operator warnings. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class SettingsIT {

    static final Path KEY = SettingsSupport.keyFile();

    @Container
    @SuppressWarnings("resource")
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("k9ops").withUsername("k9ops").withPassword("k9ops");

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

    @Autowired InstallationService installationService;
    @Autowired PolicyRepository policyRepository;
    @Autowired UserRepository userRepository;
    @Autowired PasswordHasher passwordHasher;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired MockMvc mockMvc;
    @Autowired com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Test
    void defaultPolicyValidationWarningsAndOptimisticLocking() throws Exception {
        installationService.install("owner@k9ops.test", "Owner", "Zebra-Harbor-Compass-123");
        SystemPolicy defaults = policyRepository.find().orElseThrow();
        assertThat(defaults.singleOperatorMode()).isFalse();
        assertThat(defaults.mfaRequiredForPrivilegedRoles()).isTrue();
        assertThat(defaults.auditRetentionDays()).isEqualTo(365);
        assertThat(defaults.installationCompletedAt()).isNotNull();

        // Disable MFA only so the HTTP flow can reach the admin surface deterministically.
        policyRepository.update(defaults.withMfaRequired(false, null, Instant.now()));

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", "owner@k9ops.test", "password", "Zebra-Harbor-Compass-123"))))
                .andExpect(status().isOk()).andReturn();
        jakarta.servlet.http.Cookie admin = sessionCookie(login);

        JsonNode settings = objectMapper.readTree(mockMvc.perform(get("/api/v1/admin/settings").cookie(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(settings.get("singleOperatorMode").asBoolean()).isFalse();
        assertThat(settings.get("mfaRequiredForPrivilegedRoles").asBoolean()).isFalse();
        assertThat(settings.get("installationCompletedAt").isNull()).isFalse();
        int version = settings.get("version").asInt();

        MvcResult updated = mockMvc.perform(put("/api/v1/admin/settings").cookie(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "auditRetentionDays", 400, "checkRetentionDays", 45, "version", version))))
                .andExpect(status().isOk()).andReturn();
        JsonNode afterUpdate = objectMapper.readTree(updated.getResponse().getContentAsString());
        assertThat(afterUpdate.get("auditRetentionDays").asInt()).isEqualTo(400);
        assertThat(afterUpdate.get("version").asInt()).isEqualTo(version + 1);

        mockMvc.perform(put("/api/v1/admin/settings").cookie(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "auditRetentionDays", 500, "version", version))))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/v1/admin/settings").cookie(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "auditRetentionDays", 0, "version", version + 1))))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(post("/api/v1/admin/settings/single-operator-mode").cookie(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "enabled", true, "confirmation", "yes", "version", version + 1))))
                .andExpect(status().isUnprocessableEntity());

        MvcResult enabled = mockMvc.perform(post("/api/v1/admin/settings/single-operator-mode")
                        .cookie(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "enabled", true, "confirmation", "ENABLE SINGLE-OPERATOR MODE",
                                "version", version + 1))))
                .andExpect(status().isOk()).andReturn();
        JsonNode enabledBody = objectMapper.readTree(enabled.getResponse().getContentAsString());
        assertThat(enabledBody.get("singleOperatorMode").asBoolean()).isTrue();

        JsonNode me = objectMapper.readTree(mockMvc.perform(get("/api/v1/auth/me").cookie(admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(me.get("securityWarnings").get("singleOperatorModeEnabled").asBoolean()).isTrue();

        assertThat(highSeverityPolicyChanges()).isEqualTo(1L);

        User viewer = createViewer();
        MvcResult viewerLogin = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", viewer.email(), "password", "Jungle-River-Canyon-123"))))
                .andExpect(status().isOk()).andReturn();
        jakarta.servlet.http.Cookie viewerCookie = sessionCookie(viewerLogin);
        JsonNode viewerMe = objectMapper.readTree(mockMvc.perform(get("/api/v1/auth/me").cookie(viewerCookie))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(viewerMe.get("securityWarnings").get("singleOperatorModeEnabled").asBoolean()).isTrue();
        mockMvc.perform(get("/api/v1/admin/settings").cookie(viewerCookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/admin/settings/single-operator-mode").cookie(admin).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "enabled", false, "version", enabledBody.get("version").asInt()))))
                .andExpect(status().isOk());
        assertThat(highSeverityPolicyChanges()).isEqualTo(2L);
    }

    private User createViewer() {
        Instant now = Instant.now();
        User viewer = new User(UuidV7.generate(), "viewer@k9ops.test", "Viewer",
                passwordHasher.hash("Jungle-River-Canyon-123"), UserRole.VIEWER, false, null, null, null,
                false, now, true, now, now, 0);
        userRepository.insert(viewer);
        return viewer;
    }

    private long highSeverityPolicyChanges() {
        Long count = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM audit_events WHERE action = 'POLICY_CHANGED' AND severity = 'HIGH'
                """, Long.class);
        return count == null ? 0L : count;
    }

    private jakarta.servlet.http.Cookie sessionCookie(MvcResult result) {
        String header = result.getResponse().getHeader("Set-Cookie");
        String first = header.split(";")[0];
        int equals = first.indexOf('=');
        return new jakarta.servlet.http.Cookie(first.substring(0, equals), first.substring(equals + 1));
    }

    static class SettingsSupport {
        static Path keyFile() {
            try {
                Path directory = Files.createTempDirectory("k9ops-settings-secrets");
                Path key = directory.resolve("local.key");
                byte[] bytes = new byte[32];
                new SecureRandom().nextBytes(bytes);
                Files.write(key, bytes);
                Files.setPosixFilePermissions(key,
                        Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
                return key;
            } catch (Exception e) {
                throw new ExceptionInInitializerError(e);
            }
        }
    }
}

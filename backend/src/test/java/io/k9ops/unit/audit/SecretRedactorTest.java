package io.k9ops.unit.audit;

import static org.assertj.core.api.Assertions.assertThat;

import io.k9ops.application.audit.SecretRedactor;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SecretRedactorTest {

    private final SecretRedactor redactor = new SecretRedactor();

    @Test
    void redactsSensitiveKeysRecursively() {
        Map<String, Object> redacted = redactor.redactMap(Map.of(
                "email", "admin@example.com",
                "password", "hunter2",
                "nested", Map.of("sessionToken", "abc", "note", "ok"),
                "list", List.of(Map.of("totpSecret", "JBSWY3DP"))));
        assertThat(redacted).containsEntry("email", "admin@example.com");
        assertThat(redacted).containsEntry("password", "[REDACTED]");
        assertThat(redacted.get("nested").toString()).contains("[REDACTED]").contains("ok");
        assertThat(redacted.get("list").toString()).contains("[REDACTED]");
    }

    @Test
    void redactsCredentialShapedTextInLogs() {
        String redacted = redactor.redactText("login password=hunter2 token: abc123 note=ok");
        assertThat(redacted).doesNotContain("hunter2").doesNotContain("abc123").contains("note=ok");
    }
}

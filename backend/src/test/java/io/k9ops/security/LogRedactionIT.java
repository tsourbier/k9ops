package io.k9ops.security;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import io.k9ops.adapters.logging.RedactingMessageConverter;
import org.junit.jupiter.api.Test;

class LogRedactionIT {

    @Test
    void theLogbackConverterRedactsCredentialShapedText() {
        LoggerContext context = new LoggerContext();
        LoggingEvent event = new LoggingEvent("io.k9ops.test",
                context.getLogger("io.k9ops.test"), Level.INFO,
                "login failed password=hunter2 token=abc123 user=admin@example.com", null, null);
        String output = new RedactingMessageConverter().convert(event);
        assertThat(output).doesNotContain("hunter2").doesNotContain("abc123")
                .contains("admin@example.com").contains("[REDACTED]");
    }
}

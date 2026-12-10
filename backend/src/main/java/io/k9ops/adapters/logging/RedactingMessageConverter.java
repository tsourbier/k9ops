package io.k9ops.adapters.logging;

import ch.qos.logback.classic.pattern.MessageConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import io.k9ops.application.audit.SecretRedactor;

/** Logback converter that redacts credential-shaped text before it reaches an appender. */
public class RedactingMessageConverter extends MessageConverter {

    private final SecretRedactor redactor = new SecretRedactor();

    @Override
    public String convert(ILoggingEvent event) {
        return redactor.redactText(super.convert(event));
    }
}

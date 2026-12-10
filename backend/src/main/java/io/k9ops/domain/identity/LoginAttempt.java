package io.k9ops.domain.identity;

import java.time.Instant;
import java.util.UUID;

/** A hashed login attempt used for subject and source throttling. */
public record LoginAttempt(
        UUID id,
        String subjectHash,
        String sourceHash,
        Instant occurredAt,
        boolean successful) {
}

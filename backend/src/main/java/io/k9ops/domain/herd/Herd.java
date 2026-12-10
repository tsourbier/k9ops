package io.k9ops.domain.herd;

import java.time.Instant;
import java.util.UUID;

/** A Herd groups environments. The installer creates the system-managed `k9ops-self` Herd. */
public record Herd(
        UUID id,
        String slug,
        String name,
        String description,
        boolean systemManaged,
        Integer pushReportingIntervalSeconds,
        String healthStatus,
        String healthReason,
        Instant createdAt,
        Instant updatedAt,
        int version) {
}

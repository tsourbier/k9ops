package io.k9ops.domain.herd;

import java.time.Instant;
import java.util.UUID;

public record HerdEnvironment(
        UUID id,
        UUID herdId,
        String slug,
        String name,
        String kind,
        boolean ephemeral,
        String reachabilityMode,
        String lifecycleState,
        boolean requireStagingValidation,
        Integer pushReportingIntervalSeconds,
        String healthStatus,
        String healthReason,
        Instant createdAt,
        Instant updatedAt,
        int version) {
}

package io.k9ops.domain.audit;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Append-only audit record. */
public record AuditEvent(
        UUID id,
        Instant occurredAt,
        String correlationId,
        AuditActorType actorType,
        UUID actorUserId,
        UUID actorServiceId,
        AuditAction action,
        AuditSeverity severity,
        String targetType,
        String targetId,
        UUID herdId,
        UUID herdEnvironmentId,
        UUID maintenanceOperationId,
        AuditOutcome outcome,
        boolean singleOperatorOverride,
        Map<String, Object> details) {

    public static final String TARGET_INSTALLATION = "INSTALLATION";
    public static final String TARGET_SESSION = "SESSION";
    public static final String TARGET_USER = "USER";
    public static final String TARGET_POLICY = "SYSTEM_SETTINGS";
}

package io.k9ops.web.dto;

import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.audit.AuditActorType;
import io.k9ops.domain.audit.AuditEvent;
import io.k9ops.domain.audit.AuditOutcome;
import io.k9ops.domain.audit.AuditSeverity;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AuditEventDto(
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

    public static AuditEventDto from(AuditEvent event) {
        return new AuditEventDto(event.id(), event.occurredAt(), event.correlationId(), event.actorType(),
                event.actorUserId(), event.actorServiceId(), event.action(), event.severity(),
                event.targetType(), event.targetId(), event.herdId(), event.herdEnvironmentId(),
                event.maintenanceOperationId(), event.outcome(), event.singleOperatorOverride(),
                event.details());
    }
}

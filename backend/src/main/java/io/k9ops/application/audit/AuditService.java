package io.k9ops.application.audit;

import io.k9ops.application.port.AuditRepository;
import io.k9ops.application.port.ClockProvider;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.audit.AuditActor;
import io.k9ops.domain.audit.AuditEvent;
import io.k9ops.domain.audit.AuditOutcome;
import io.k9ops.domain.audit.AuditSeverity;
import io.k9ops.domain.shared.UuidV7;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Single writer for the append-only audit trail. */
@Service
public class AuditService {

    private final AuditRepository repository;
    private final SecretRedactor redactor;
    private final ClockProvider clock;

    public AuditService(AuditRepository repository, SecretRedactor redactor, ClockProvider clock) {
        this.repository = repository;
        this.redactor = redactor;
        this.clock = clock;
    }

    public AuditEvent record(AuditActor actor, AuditAction action, AuditSeverity severity,
            String targetType, String targetId, AuditOutcome outcome,
            boolean singleOperatorOverride, Map<String, Object> details) {
        AuditEvent event = new AuditEvent(
                UuidV7.generate(),
                clock.now(),
                CorrelationContext.currentOrNew(),
                actor.type(),
                actor.userId(),
                actor.serviceId(),
                action,
                severity,
                targetType,
                targetId,
                null,
                null,
                null,
                outcome,
                singleOperatorOverride,
                redactor.redactMap(details));
        repository.insert(event);
        return event;
    }

    public AuditEvent success(AuditActor actor, AuditAction action, String targetType, String targetId,
            Map<String, Object> details) {
        return record(actor, action, AuditSeverity.INFO, targetType, targetId, AuditOutcome.SUCCESS,
                false, details);
    }

    public AuditEvent success(AuditActor actor, AuditAction action, AuditSeverity severity,
            String targetType, String targetId, Map<String, Object> details) {
        return record(actor, action, severity, targetType, targetId, AuditOutcome.SUCCESS, false, details);
    }

    public AuditEvent denied(AuditActor actor, AuditAction action, String targetType, String targetId,
            Map<String, Object> details) {
        return record(actor, action, AuditSeverity.WARNING, targetType, targetId, AuditOutcome.DENIED,
                false, details);
    }

    public AuditEvent failure(AuditActor actor, AuditAction action, String targetType, String targetId,
            Map<String, Object> details) {
        return record(actor, action, AuditSeverity.WARNING, targetType, targetId, AuditOutcome.FAILURE,
                false, details);
    }
}

package io.k9ops.application.port;

import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.audit.AuditActorType;
import io.k9ops.domain.audit.AuditEvent;
import io.k9ops.domain.audit.AuditOutcome;
import io.k9ops.domain.audit.AuditSeverity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AuditRepository {

    void insert(AuditEvent event);

    List<AuditEvent> query(AuditQuery query);

    long count(AuditQuery query);

    record AuditQuery(
            Instant from,
            Instant to,
            AuditActorType actorType,
            UUID actorId,
            AuditAction action,
            AuditSeverity severity,
            String targetType,
            String targetId,
            AuditOutcome outcome,
            int page,
            int size) {
        public int offset() {
            return page * size;
        }
    }
}

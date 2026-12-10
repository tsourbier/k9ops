package io.k9ops.application.audit;

import io.k9ops.application.PageResult;
import io.k9ops.application.port.AuditRepository;
import io.k9ops.application.security.ActorProvider;
import io.k9ops.application.security.CurrentUser;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.audit.AuditActor;
import io.k9ops.domain.audit.AuditActorType;
import io.k9ops.domain.audit.AuditEvent;
import io.k9ops.domain.audit.AuditOutcome;
import io.k9ops.domain.audit.AuditSeverity;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Administrator-only read model over the immutable audit trail. */
@Service
public class AuditQueryService {

    private final AuditRepository repository;
    private final AuditService auditService;
    private final ActorProvider actorProvider;

    public AuditQueryService(AuditRepository repository, AuditService auditService, ActorProvider actorProvider) {
        this.repository = repository;
        this.auditService = auditService;
        this.actorProvider = actorProvider;
    }

    public PageResult<AuditEvent> query(Instant from, Instant to, AuditActorType actorType, UUID actorId,
            AuditAction action, AuditSeverity severity, String targetType, String targetId,
            AuditOutcome outcome, int page, int size) {
        CurrentUser current = actorProvider.requireCurrent();
        if (!current.isAdmin()) {
            auditService.denied(current.auditActor(), AuditAction.AUTHZ_DENIED, "AUDIT_EVENTS", null,
                    Map.of("endpoint", "audit-list"));
            throw new DomainException(ErrorCodes.AUTH_FORBIDDEN, "Administrator role is required");
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        AuditRepository.AuditQuery query = new AuditRepository.AuditQuery(from, to, actorType, actorId,
                action, severity, targetType, targetId, outcome, safePage, safeSize);
        return new PageResult<>(repository.query(query), safePage, safeSize, repository.count(query));
    }

    public AuditActor currentActor() {
        return actorProvider.requireCurrent().auditActor();
    }
}

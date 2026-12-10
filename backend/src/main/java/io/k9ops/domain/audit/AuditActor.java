package io.k9ops.domain.audit;

import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.util.UUID;

/** The actor attached to an audit event, validated against the actor rules. */
public record AuditActor(AuditActorType type, UUID userId, UUID serviceId) {

    public static AuditActor user(UUID userId) {
        return new AuditActor(AuditActorType.USER, userId, null);
    }

    public static AuditActor service(UUID serviceId) {
        return new AuditActor(AuditActorType.SERVICE, null, serviceId);
    }

    public static AuditActor system() {
        return new AuditActor(AuditActorType.SYSTEM, null, null);
    }

    public static AuditActor unauthenticated() {
        return new AuditActor(AuditActorType.UNAUTHENTICATED, null, null);
    }

    public AuditActor {
        boolean valid = switch (type) {
            case USER -> userId != null && serviceId == null;
            case SERVICE -> serviceId != null && userId == null;
            case SYSTEM, UNAUTHENTICATED -> userId == null && serviceId == null;
        };
        if (!valid) {
            throw new DomainException(ErrorCodes.INTERNAL_ERROR, "Invalid audit actor shape for " + type);
        }
    }
}

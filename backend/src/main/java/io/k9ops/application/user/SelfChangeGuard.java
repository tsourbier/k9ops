package io.k9ops.application.user;

import io.k9ops.application.audit.AuditService;
import io.k9ops.application.security.CurrentUser;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** A user may not change their own role or reactivate themselves. */
@Component
public class SelfChangeGuard {

    private final AuditService auditService;

    public SelfChangeGuard(AuditService auditService) {
        this.auditService = auditService;
    }

    public void checkRoleChange(CurrentUser actor, UUID targetId, UserRole currentRole, UserRole newRole) {
        if (actor.id().equals(targetId) && newRole != currentRole) {
            auditService.denied(actor.auditActor(), AuditAction.AUTHZ_DENIED, "USER", targetId.toString(),
                    Map.of("reason", "self_role_change"));
            throw new DomainException(ErrorCodes.AUTH_FORBIDDEN, "You cannot change your own role");
        }
    }

    public void checkSelfReactivation(CurrentUser actor, UUID targetId) {
        if (actor.id().equals(targetId)) {
            auditService.denied(actor.auditActor(), AuditAction.AUTHZ_DENIED, "USER", targetId.toString(),
                    Map.of("reason", "self_reactivation"));
            throw new DomainException(ErrorCodes.AUTH_FORBIDDEN, "You cannot reactivate your own account");
        }
    }
}

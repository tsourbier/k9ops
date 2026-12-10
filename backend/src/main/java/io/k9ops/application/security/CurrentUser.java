package io.k9ops.application.security;

import io.k9ops.domain.audit.AuditActor;
import io.k9ops.domain.identity.SessionState;
import io.k9ops.domain.identity.UserRole;
import java.util.UUID;

/** Authenticated principal resolved from the server-side session on each request. */
public record CurrentUser(
        UUID id,
        String email,
        String displayName,
        UserRole role,
        UUID sessionId,
        SessionState sessionState) {

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public AuditActor auditActor() {
        return AuditActor.user(id);
    }
}

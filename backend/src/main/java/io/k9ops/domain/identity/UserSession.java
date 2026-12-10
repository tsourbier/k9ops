package io.k9ops.domain.identity;

import java.time.Instant;
import java.util.UUID;

/** Server-side session. The raw token is never stored in this object. */
public record UserSession(
        UUID id,
        UUID userId,
        String tokenHash,
        SessionState state,
        Instant createdAt,
        Instant lastSeenAt,
        Instant idleExpiresAt,
        Instant absoluteExpiresAt,
        Instant revokedAt,
        RevokeReason revokeReason,
        String createdIp,
        String userAgent,
        int version) {

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpiredAt(Instant now) {
        return !now.isBefore(idleExpiresAt) || !now.isBefore(absoluteExpiresAt);
    }

    public boolean isValidAt(Instant now) {
        return !isRevoked() && !isExpiredAt(now);
    }

    public UserSession withState(SessionState newState, String newTokenHash, Instant now,
            Instant newIdleExpiry, Instant newAbsoluteExpiry) {
        return new UserSession(id, userId, newTokenHash, newState, createdAt, now, newIdleExpiry,
                newAbsoluteExpiry, null, null, createdIp, userAgent, version);
    }

    public UserSession withLastSeen(Instant now, Instant newIdleExpiry) {
        return new UserSession(id, userId, tokenHash, state, createdAt, now, newIdleExpiry,
                absoluteExpiresAt, revokedAt, revokeReason, createdIp, userAgent, version);
    }
}

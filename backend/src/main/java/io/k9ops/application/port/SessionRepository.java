package io.k9ops.application.port;

import io.k9ops.domain.identity.RevokeReason;
import io.k9ops.domain.identity.UserSession;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface SessionRepository {

    void insert(UserSession session);

    Optional<UserSession> findByTokenHash(String tokenHash);

    Optional<UserSession> findById(UUID id);

    boolean update(UserSession session);

    int revokeAllForUser(UUID userId, UUID exceptSessionId, Instant revokedAt, RevokeReason reason);

    int deleteExpiredOrRevokedBefore(Instant cutoff);

    void deleteById(UUID id);
}

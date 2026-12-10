package io.k9ops.application.auth;

import io.k9ops.application.port.ClockProvider;
import io.k9ops.application.port.SessionRepository;
import io.k9ops.application.port.UserRepository;
import io.k9ops.domain.identity.RevokeReason;
import io.k9ops.domain.identity.SessionState;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserSession;
import io.k9ops.domain.shared.UuidV7;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Issues, resolves, rotates and revokes opaque server-side sessions. Only the
 * SHA-256 hash of the token is persisted.
 */
@Service
public class SessionService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration TOUCH_INTERVAL = Duration.ofMinutes(1);

    private final SessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final ClockProvider clock;
    private final Duration idleTimeout;
    private final Duration absoluteTimeout;
    private final Duration restrictedTimeout;

    public SessionService(SessionRepository sessionRepository, UserRepository userRepository,
            ClockProvider clock, SessionTimeouts timeouts) {
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
        this.clock = clock;
        this.idleTimeout = timeouts.idle();
        this.absoluteTimeout = timeouts.absolute();
        this.restrictedTimeout = timeouts.restricted();
    }

    public IssuedSession create(UUID userId, SessionState state, String ip, String userAgent) {
        Instant now = clock.now();
        String rawToken = newToken();
        Duration absolute = state.isRestricted() ? restrictedTimeout : absoluteTimeout;
        UserSession session = new UserSession(
                UuidV7.generate(),
                userId,
                hash(rawToken),
                state,
                now,
                now,
                now.plus(absolute),
                now.plus(absolute),
                null,
                null,
                ip,
                truncate(userAgent, 512),
                0);
        sessionRepository.insert(session);
        return new IssuedSession(rawToken, session);
    }

    public Optional<ResolvedSession> resolve(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        Optional<UserSession> found = sessionRepository.findByTokenHash(hash(rawToken));
        if (found.isEmpty()) {
            return Optional.empty();
        }
        UserSession session = found.get();
        Instant now = clock.now();
        if (!session.isValidAt(now)) {
            if (!session.isRevoked()) {
                revokeInternal(session, RevokeReason.SECURITY);
            }
            return Optional.empty();
        }
        Optional<User> user = userRepository.findById(session.userId());
        if (user.isEmpty() || !user.get().active()) {
            revokeInternal(session, RevokeReason.SECURITY);
            return Optional.empty();
        }
        UserSession effective = touch(session, now);
        return Optional.of(new ResolvedSession(effective, user.get()));
    }

    public IssuedSession rotate(UserSession session, SessionState newState) {
        Instant now = clock.now();
        String rawToken = newToken();
        Instant absoluteExpiry;
        Duration idleWindow;
        if (newState.isRestricted()) {
            absoluteExpiry = now.plus(restrictedTimeout);
            idleWindow = restrictedTimeout;
        } else {
            absoluteExpiry = session.createdAt().plus(absoluteTimeout);
            if (!absoluteExpiry.isAfter(now)) {
                absoluteExpiry = now.plus(absoluteTimeout);
            }
            idleWindow = idleTimeout;
        }
        Instant idleExpiry = now.plus(idleWindow);
        if (idleExpiry.isAfter(absoluteExpiry)) {
            idleExpiry = absoluteExpiry;
        }
        UserSession updated = new UserSession(session.id(), session.userId(), hash(rawToken), newState,
                session.createdAt(), now, idleExpiry, absoluteExpiry, null, null,
                session.createdIp(), session.userAgent(), session.version());
        if (!sessionRepository.update(updated)) {
            UserSession current = sessionRepository.findById(session.id()).orElse(session);
            updated = new UserSession(current.id(), current.userId(), hash(rawToken), newState,
                    current.createdAt(), now, idleExpiry, absoluteExpiry, null, null,
                    current.createdIp(), current.userAgent(), current.version());
            sessionRepository.update(updated);
        }
        return new IssuedSession(rawToken, updated);
    }

    public Optional<UserSession> findById(UUID id) {
        return sessionRepository.findById(id);
    }

    public void revoke(UserSession session, RevokeReason reason) {
        revokeInternal(session, reason);
    }

    public int revokeAllForUser(UUID userId, RevokeReason reason, UUID exceptSessionId) {
        return sessionRepository.revokeAllForUser(userId, exceptSessionId, clock.now(), reason);
    }

    public int purgeExpiredOrRevoked(Duration retention) {
        return sessionRepository.deleteExpiredOrRevokedBefore(clock.now().minus(retention));
    }

    public String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private UserSession touch(UserSession session, Instant now) {
        if (Duration.between(session.lastSeenAt(), now).compareTo(TOUCH_INTERVAL) < 0) {
            return session;
        }
        Instant idleExpiry = now.plus(idleTimeout);
        if (idleExpiry.isAfter(session.absoluteExpiresAt())) {
            idleExpiry = session.absoluteExpiresAt();
        }
        UserSession touched = session.withLastSeen(now, idleExpiry);
        sessionRepository.update(touched);
        return touched;
    }

    private void revokeInternal(UserSession session, RevokeReason reason) {
        UserSession revoked = new UserSession(session.id(), session.userId(), session.tokenHash(),
                session.state(), session.createdAt(), session.lastSeenAt(), session.idleExpiresAt(),
                session.absoluteExpiresAt(), clock.now(), reason, session.createdIp(), session.userAgent(),
                session.version());
        sessionRepository.update(revoked);
    }

    private String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}

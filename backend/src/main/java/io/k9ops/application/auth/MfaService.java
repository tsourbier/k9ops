package io.k9ops.application.auth;

import io.k9ops.application.audit.AuditService;
import io.k9ops.application.port.ClockProvider;
import io.k9ops.application.port.SecretsProvider;
import io.k9ops.application.port.TotpVerifier;
import io.k9ops.application.port.UserRepository;
import io.k9ops.application.security.ActorProvider;
import io.k9ops.application.security.CurrentUser;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.audit.AuditActor;
import io.k9ops.domain.audit.AuditEvent;
import io.k9ops.domain.audit.AuditSeverity;
import io.k9ops.domain.identity.RevokeReason;
import io.k9ops.domain.identity.SessionState;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserSession;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** TOTP enrollment, challenge verification and administrative reset. */
@Service
public class MfaService {

    private static final String ISSUER = "K9Ops";

    private final UserRepository userRepository;
    private final SecretsProvider secretsProvider;
    private final TotpVerifier totpVerifier;
    private final SessionService sessionService;
    private final AuditService auditService;
    private final ActorProvider actorProvider;
    private final MfaSecretPaths secretPaths;
    private final ClockProvider clock;

    public MfaService(UserRepository userRepository, SecretsProvider secretsProvider, TotpVerifier totpVerifier,
            SessionService sessionService, AuditService auditService, ActorProvider actorProvider,
            MfaSecretPaths secretPaths, ClockProvider clock) {
        this.userRepository = userRepository;
        this.secretsProvider = secretsProvider;
        this.totpVerifier = totpVerifier;
        this.sessionService = sessionService;
        this.auditService = auditService;
        this.actorProvider = actorProvider;
        this.secretPaths = secretPaths;
        this.clock = clock;
    }

    @Transactional
    public MfaEnrollmentStart startEnrollment() {
        CurrentUser actor = actorProvider.requireCurrent();
        if (actor.sessionState() != SessionState.MFA_ENROLLMENT_REQUIRED
                && actor.sessionState() != SessionState.ACTIVE) {
            throw new DomainException(ErrorCodes.SESSION_STATE_CONFLICT,
                    "MFA enrollment is not available in the current session state");
        }
        User user = load(actor.id());
        String secret = totpVerifier.generateSecret();
        String reference = secretsProvider.put(secretPaths.forUser(user.id()), secret);
        Instant now = clock.now();
        if (!userRepository.update(user.withMfaPending(reference, now))) {
            throw new DomainException(ErrorCodes.USER_VERSION_CONFLICT, "The account changed concurrently");
        }
        auditService.success(actor.auditActor(), AuditAction.SECRET_ACCESSED, AuditSeverity.INFO,
                AuditEvent.TARGET_USER, user.id().toString(),
                Map.of("purpose", "MFA_ENROLL", "secretRef", reference));
        return new MfaEnrollmentStart(secret,
                totpVerifier.otpauthUri(ISSUER, user.email(), secret), now.plus(Duration.ofHours(24)));
    }

    @Transactional
    public MfaResult verifyEnrollment(String code) {
        CurrentUser actor = actorProvider.requireCurrent();
        if (actor.sessionState() != SessionState.MFA_ENROLLMENT_REQUIRED
                && actor.sessionState() != SessionState.ACTIVE) {
            throw new DomainException(ErrorCodes.SESSION_STATE_CONFLICT,
                    "MFA enrollment is not available in the current session state");
        }
        User user = load(actor.id());
        if (user.mfaSecretRef() == null) {
            throw new DomainException(ErrorCodes.SESSION_STATE_CONFLICT, "No MFA enrollment is pending");
        }
        String secret = readSecret(actor, user);
        if (!totpVerifier.verify(secret, code, clock.now())) {
            auditService.failure(actor.auditActor(), AuditAction.AUTH_FAILED, AuditEvent.TARGET_USER,
                    user.id().toString(), Map.of("reason", "invalid_mfa_code", "stage", "enrollment"));
            throw new DomainException(ErrorCodes.AUTH_INVALID_CREDENTIALS, "Invalid verification code");
        }
        Instant now = clock.now();
        if (!userRepository.update(user.withMfaEnrolled(user.mfaSecretRef(), now))) {
            throw new DomainException(ErrorCodes.USER_VERSION_CONFLICT, "The account changed concurrently");
        }
        auditService.success(actor.auditActor(), AuditAction.MFA_ENROLLED, AuditEvent.TARGET_USER,
                user.id().toString(), Map.of("channel", "web"));
        return activateSession(actor);
    }

    @Transactional
    public MfaResult verifyChallenge(String code) {
        CurrentUser actor = actorProvider.requireCurrent();
        if (actor.sessionState() != SessionState.MFA_CHALLENGE_REQUIRED) {
            throw new DomainException(ErrorCodes.SESSION_STATE_CONFLICT,
                    "MFA verification is not required in the current session state");
        }
        User user = load(actor.id());
        if (!user.mfaEnabled() || user.mfaSecretRef() == null) {
            throw new DomainException(ErrorCodes.SESSION_STATE_CONFLICT, "MFA is not enrolled for this account");
        }
        String secret = readSecret(actor, user);
        if (!totpVerifier.verify(secret, code, clock.now())) {
            auditService.failure(actor.auditActor(), AuditAction.AUTH_FAILED, AuditEvent.TARGET_SESSION,
                    actor.sessionId().toString(), Map.of("reason", "invalid_mfa_code", "stage", "challenge"));
            throw new DomainException(ErrorCodes.AUTH_INVALID_CREDENTIALS, "Invalid verification code");
        }
        MfaResult result = activateSession(actor);
        auditService.success(actor.auditActor(), AuditAction.AUTH_LOGIN, AuditEvent.TARGET_SESSION,
                actor.sessionId().toString(), Map.of("state", SessionState.ACTIVE.name(), "mfa", "true"));
        return result;
    }

    @Transactional
    public void reset(UUID targetUserId, AuditActor actor, String channel) {
        User user = load(targetUserId);
        if (user.mfaSecretRef() != null) {
            String reference = user.mfaSecretRef();
            secretsProvider.delete(reference);
            user = user.withMfaCleared(clock.now());
            if (!userRepository.update(user)) {
                throw new DomainException(ErrorCodes.USER_VERSION_CONFLICT, "The account changed concurrently");
            }
        }
        sessionService.revokeAllForUser(targetUserId, RevokeReason.MFA_RESET, null);
        auditService.record(actor, AuditAction.USER_MFA_RESET, AuditSeverity.WARNING, "USER",
                targetUserId.toString(), io.k9ops.domain.audit.AuditOutcome.SUCCESS, false,
                Map.of("channel", channel));
    }

    private MfaResult activateSession(CurrentUser actor) {
        UserSession session = sessionService.findById(actor.sessionId())
                .orElseThrow(() -> new DomainException(ErrorCodes.SESSION_INVALID, "Session no longer exists"));
        IssuedSession rotated = sessionService.rotate(session, SessionState.ACTIVE);
        return new MfaResult(rotated.rawToken(), SessionState.ACTIVE);
    }

    private String readSecret(CurrentUser actor, User user) {
        String secret = secretsProvider.get(user.mfaSecretRef())
                .orElseThrow(() -> new DomainException(ErrorCodes.SECRETS_UNAVAILABLE,
                        "The MFA secret could not be read"));
        auditService.success(actor.auditActor(), AuditAction.SECRET_ACCESSED, AuditSeverity.INFO,
                AuditEvent.TARGET_USER, user.id().toString(),
                Map.of("purpose", "MFA_VERIFY", "secretRef", user.mfaSecretRef()));
        return secret;
    }

    private User load(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new DomainException(ErrorCodes.USER_NOT_FOUND, "User not found"));
    }
}

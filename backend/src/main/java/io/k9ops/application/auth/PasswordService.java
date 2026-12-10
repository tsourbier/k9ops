package io.k9ops.application.auth;

import io.k9ops.application.audit.AuditService;
import io.k9ops.application.port.ClockProvider;
import io.k9ops.application.port.PasswordHasher;
import io.k9ops.application.port.UserRepository;
import io.k9ops.application.security.ActorProvider;
import io.k9ops.application.security.CurrentUser;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.identity.PasswordPolicy;
import io.k9ops.domain.identity.RevokeReason;
import io.k9ops.domain.identity.SessionState;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserSession;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Self-service password change with re-authentication and other-session revocation. */
@Service
public class PasswordService {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final SessionService sessionService;
    private final AuthenticationService authenticationService;
    private final AuditService auditService;
    private final ActorProvider actorProvider;
    private final ClockProvider clock;

    public PasswordService(UserRepository userRepository, PasswordHasher passwordHasher,
            SessionService sessionService, AuthenticationService authenticationService,
            AuditService auditService, ActorProvider actorProvider, ClockProvider clock) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.sessionService = sessionService;
        this.authenticationService = authenticationService;
        this.auditService = auditService;
        this.actorProvider = actorProvider;
        this.clock = clock;
    }

    @Transactional
    public PasswordChangeResult changePassword(String currentPassword, String newPassword, String confirmPassword) {
        CurrentUser actor = actorProvider.requireCurrent();
        if (actor.sessionState() != SessionState.ACTIVE
                && actor.sessionState() != SessionState.PASSWORD_CHANGE_REQUIRED) {
            throw new DomainException(ErrorCodes.SESSION_STATE_CONFLICT,
                    "A password change is not available in the current session state");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new DomainException(ErrorCodes.VALIDATION_FAILED, "New password confirmation does not match");
        }
        User user = userRepository.findById(actor.id())
                .orElseThrow(() -> new DomainException(ErrorCodes.SESSION_INVALID, "User no longer exists"));
        if (!passwordHasher.matches(currentPassword, user.passwordHash())) {
            auditService.failure(actor.auditActor(), AuditAction.AUTH_FAILED, "USER", actor.id().toString(),
                    Map.of("reason", "current_password_invalid"));
            throw new DomainException(ErrorCodes.AUTH_INVALID_CREDENTIALS, "Current password is incorrect");
        }
        PasswordPolicy.validate(user.email(), user.displayName(), newPassword);
        if (passwordHasher.matches(newPassword, user.passwordHash())) {
            throw new DomainException(ErrorCodes.VALIDATION_FAILED, "New password must differ from the current password");
        }
        Instant now = clock.now();
        User updated = user.withPassword(passwordHasher.hash(newPassword), false, now);
        if (!userRepository.update(updated)) {
            throw new DomainException(ErrorCodes.USER_VERSION_CONFLICT, "The account changed concurrently");
        }
        sessionService.revokeAllForUser(user.id(), RevokeReason.PASSWORD_CHANGED, actor.sessionId());
        auditService.success(actor.auditActor(), AuditAction.USER_PASSWORD_CHANGED, "USER", user.id().toString(),
                Map.of("channel", "web"));

        UserSession session = sessionService.findById(actor.sessionId())
                .orElseThrow(() -> new DomainException(ErrorCodes.SESSION_INVALID, "Session no longer exists"));
        SessionState next = actor.sessionState() == SessionState.ACTIVE
                ? SessionState.ACTIVE
                : authenticationService.nextState(updated);
        IssuedSession rotated = sessionService.rotate(session, next);
        return new PasswordChangeResult(rotated.rawToken(), next);
    }
}

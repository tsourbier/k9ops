package io.k9ops.application.auth;

import io.k9ops.application.audit.AuditService;
import io.k9ops.application.port.PasswordHasher;
import io.k9ops.application.port.PolicyRepository;
import io.k9ops.application.port.UserRepository;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.audit.AuditActor;
import io.k9ops.domain.audit.AuditEvent;
import io.k9ops.domain.identity.EmailAddress;
import io.k9ops.domain.identity.SessionState;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.policy.SystemPolicy;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Password authentication with generic failures, dummy-hash timing and state selection. */
@Service
public class AuthenticationService {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final PolicyRepository policyRepository;
    private final SessionService sessionService;
    private final LoginThrottleService throttleService;
    private final AuditService auditService;

    public AuthenticationService(UserRepository userRepository, PasswordHasher passwordHasher,
            PolicyRepository policyRepository, SessionService sessionService,
            LoginThrottleService throttleService, AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.policyRepository = policyRepository;
        this.sessionService = sessionService;
        this.throttleService = throttleService;
        this.auditService = auditService;
    }

    public AuthenticationResult authenticate(String emailInput, String password, String sourceIp, String userAgent) {
        String normalized = normalize(emailInput);
        String subjectHash = throttleService.subjectHash(normalized);
        String sourceHash = throttleService.sourceHash(sourceIp);
        throttleService.requireAllowed(subjectHash, sourceHash);

        Optional<User> candidate = normalized.isEmpty() ? Optional.empty() : userRepository.findByEmail(normalized);
        String encodedHash = candidate.map(User::passwordHash).orElseGet(passwordHasher::dummyHash);
        boolean passwordMatches = passwordHasher.matches(password, encodedHash);
        boolean usable = candidate.isPresent() && candidate.get().active();

        if (!passwordMatches || !usable) {
            throttleService.record(subjectHash, sourceHash, false);
            auditService.failure(AuditActor.unauthenticated(), AuditAction.AUTH_FAILED, "SESSION", null,
                    Map.of("reason", candidate.isEmpty() ? "unknown_account" : "invalid_credentials"));
            throw new DomainException(ErrorCodes.AUTH_INVALID_CREDENTIALS, "Invalid email or password");
        }

        User user = candidate.get();
        throttleService.record(subjectHash, sourceHash, true);
        SessionState state = nextState(user);
        IssuedSession issued = sessionService.create(user.id(), state, sourceIp, userAgent);
        auditService.success(AuditActor.user(user.id()), AuditAction.AUTH_LOGIN, AuditEvent.TARGET_SESSION,
                issued.session().id().toString(), Map.of("state", state.name()));
        return new AuthenticationResult(user, issued.rawToken(), state);
    }

    public SessionState nextState(User user) {
        if (user.mustChangePassword()) {
            return SessionState.PASSWORD_CHANGE_REQUIRED;
        }
        SystemPolicy policy = policyRepository.find().orElse(null);
        boolean mfaRequired = policy == null || policy.mfaRequiredForPrivilegedRoles();
        if (mfaRequired && user.isPrivileged() && !user.mfaEnabled()) {
            return SessionState.MFA_ENROLLMENT_REQUIRED;
        }
        if (user.mfaEnabled()) {
            return SessionState.MFA_CHALLENGE_REQUIRED;
        }
        return SessionState.ACTIVE;
    }

    private String normalize(String emailInput) {
        try {
            return EmailAddress.normalize(emailInput);
        } catch (DomainException e) {
            return emailInput == null ? "" : emailInput.trim().toLowerCase(Locale.ROOT);
        }
    }
}

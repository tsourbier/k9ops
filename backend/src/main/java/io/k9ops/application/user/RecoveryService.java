package io.k9ops.application.user;

import io.k9ops.application.audit.AuditService;
import io.k9ops.application.auth.LoginThrottleService;
import io.k9ops.application.auth.MfaService;
import io.k9ops.application.auth.SessionService;
import io.k9ops.application.port.ClockProvider;
import io.k9ops.application.port.PasswordHasher;
import io.k9ops.application.port.UserRepository;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.audit.AuditActor;
import io.k9ops.domain.audit.AuditEvent;
import io.k9ops.domain.identity.RevokeReason;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import io.k9ops.domain.shared.NotFoundException;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Host-level recovery operations shared by the CLI and its tests. */
@Service
public class RecoveryService {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final TemporaryPasswordGenerator temporaryPasswordGenerator;
    private final SessionService sessionService;
    private final MfaService mfaService;
    private final LoginThrottleService throttleService;
    private final AuditService auditService;
    private final ClockProvider clock;

    public RecoveryService(UserRepository userRepository, PasswordHasher passwordHasher,
            TemporaryPasswordGenerator temporaryPasswordGenerator, SessionService sessionService,
            MfaService mfaService, LoginThrottleService throttleService, AuditService auditService,
            ClockProvider clock) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.temporaryPasswordGenerator = temporaryPasswordGenerator;
        this.sessionService = sessionService;
        this.mfaService = mfaService;
        this.throttleService = throttleService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public String resetPassword(UUID userId) {
        User user = load(userId);
        String temporary = temporaryPasswordGenerator.generate();
        Instant now = clock.now();
        if (!userRepository.update(user.withPassword(passwordHasher.hash(temporary), true, now))) {
            throw new DomainException(ErrorCodes.USER_VERSION_CONFLICT, "The account changed concurrently");
        }
        sessionService.revokeAllForUser(userId, RevokeReason.PASSWORD_RESET, null);
        auditService.success(AuditActor.system(), AuditAction.USER_PASSWORD_RESET, AuditEvent.TARGET_USER,
                userId.toString(), Map.of("channel", "cli", "command", "admin reset-password"));
        return temporary;
    }

    @Transactional
    public void resetMfa(UUID userId) {
        load(userId);
        mfaService.reset(userId, AuditActor.system(), "cli");
    }

    @Transactional
    public void unlock(String normalizedEmail) {
        throttleService.unlock(normalizedEmail);
        auditService.success(AuditActor.system(), AuditAction.USER_UNLOCKED, AuditEvent.TARGET_USER,
                normalizedEmail, Map.of("channel", "cli", "command", "admin unlock"));
    }

    private User load(UUID userId) {
        return userRepository.findById(userId).orElseThrow(() -> new NotFoundException("User not found"));
    }
}

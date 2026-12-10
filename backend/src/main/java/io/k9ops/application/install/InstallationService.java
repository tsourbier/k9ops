package io.k9ops.application.install;

import io.k9ops.application.audit.AuditService;
import io.k9ops.application.port.ClockProvider;
import io.k9ops.application.port.HerdRepository;
import io.k9ops.application.port.PasswordHasher;
import io.k9ops.application.port.PolicyRepository;
import io.k9ops.application.port.UserRepository;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.audit.AuditActor;
import io.k9ops.domain.audit.AuditEvent;
import io.k9ops.domain.audit.AuditOutcome;
import io.k9ops.domain.audit.AuditSeverity;
import io.k9ops.domain.herd.Herd;
import io.k9ops.domain.herd.HerdEnvironment;
import io.k9ops.domain.identity.DisplayName;
import io.k9ops.domain.identity.EmailAddress;
import io.k9ops.domain.identity.PasswordPolicy;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.domain.policy.SystemPolicy;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import io.k9ops.domain.shared.UuidV7;
import java.time.Instant;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Creates the first administrator, singleton policy, system-managed Herd and
 * production Environment in one transaction guarded by an advisory lock. No
 * browser setup endpoint and no default credential exist.
 */
@Service
public class InstallationService {

    public static final String SELF_HERD_SLUG = "k9ops-self";
    public static final String PRODUCTION_ENVIRONMENT_SLUG = "production";

    private final UserRepository userRepository;
    private final PolicyRepository policyRepository;
    private final HerdRepository herdRepository;
    private final PasswordHasher passwordHasher;
    private final AuditService auditService;
    private final ClockProvider clock;
    private final NamedParameterJdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final TransactionTemplate requiresNew;
    private final long advisoryLockKey;

    public InstallationService(UserRepository userRepository, PolicyRepository policyRepository,
            HerdRepository herdRepository, PasswordHasher passwordHasher, AuditService auditService,
            ClockProvider clock, NamedParameterJdbcTemplate jdbc, PlatformTransactionManager transactionManager,
            InstallationSettings settings) {
        this.userRepository = userRepository;
        this.policyRepository = policyRepository;
        this.herdRepository = herdRepository;
        this.passwordHasher = passwordHasher;
        this.auditService = auditService;
        this.clock = clock;
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(transactionManager);
        this.requiresNew = new TransactionTemplate(transactionManager);
        this.requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.advisoryLockKey = settings.advisoryLockKey();
    }

    public InstallationResult install(String emailInput, String displayNameInput, String password) {
        EmailAddress email = EmailAddress.of(emailInput);
        DisplayName displayName = DisplayName.of(displayNameInput);
        PasswordPolicy.validate(email.value(), displayName.value(), password);
        try {
            transaction.executeWithoutResult(status -> {
                jdbc.query("SELECT pg_advisory_xact_lock(:key)",
                        new MapSqlParameterSource("key", advisoryLockKey), rs -> null);
                if (isInstalled()) {
                    throw new AlreadyInstalledException();
                }
                createInstallation(email, displayName, password);
            });
            return new InstallationResult(email.value());
        } catch (AlreadyInstalledException e) {
            auditRefusal();
            throw new DomainException(ErrorCodes.INSTALL_ALREADY_COMPLETE,
                    "K9Ops is already installed; nothing was changed");
        }
    }

    /** Audits and reports an existing installation without prompting for credentials. */
    public boolean refuseIfInstalled() {
        if (!isInstalled()) {
            return false;
        }
        auditRefusal();
        return true;
    }

    public boolean isInstalled() {
        return policyRepository.find().map(policy -> policy.installationCompletedAt() != null).orElse(false)
                || userRepository.countActiveAdmins() > 0;
    }

    private void createInstallation(EmailAddress email, DisplayName displayName, String password) {
        Instant now = clock.now();
        User administrator = new User(UuidV7.generate(), email.value(), displayName.value(),
                passwordHasher.hash(password), UserRole.ADMIN, false, null, null, null, false, now,
                true, now, now, 0);
        try {
            userRepository.insert(administrator);
        } catch (DuplicateKeyException e) {
            throw new DomainException(ErrorCodes.USER_EMAIL_CONFLICT, "A user with this email already exists");
        }
        SystemPolicy policy = SystemPolicy.defaults(now, administrator.id());
        policyRepository.insert(policy);

        Herd herd = new Herd(UuidV7.generate(), SELF_HERD_SLUG, "K9Ops Self",
                "System-managed Herd for the K9Ops instance itself.", true, null, "UNKNOWN", null,
                now, now, 0);
        herdRepository.insertHerd(herd);
        HerdEnvironment environment = new HerdEnvironment(UuidV7.generate(), herd.id(),
                PRODUCTION_ENVIRONMENT_SLUG, "Production", "PRODUCTION", false, "DIRECT_REACHABLE",
                "ACTIVE", false, null, "UNKNOWN", null, now, now, 0);
        herdRepository.insertEnvironment(environment);

        auditService.success(AuditActor.system(), AuditAction.INSTALL_COMPLETED,
                AuditEvent.TARGET_INSTALLATION, administrator.id().toString(),
                Map.of("administratorEmail", administrator.email()));
    }

    private void auditRefusal() {
        requiresNew.executeWithoutResult(status -> auditService.record(AuditActor.system(),
                AuditAction.INSTALL_REFUSED, AuditSeverity.WARNING, AuditEvent.TARGET_INSTALLATION, "installation",
                AuditOutcome.DENIED, false, Map.of("reason", "already_installed")));
    }

    private static final class AlreadyInstalledException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}

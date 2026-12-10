package io.k9ops.application.policy;

import io.k9ops.application.audit.AuditService;
import io.k9ops.application.port.ClockProvider;
import io.k9ops.application.port.PolicyRepository;
import io.k9ops.application.security.ActorProvider;
import io.k9ops.application.security.CurrentUser;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.audit.AuditEvent;
import io.k9ops.domain.audit.AuditSeverity;
import io.k9ops.domain.policy.SystemPolicy;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** ADMIN-only policy read and update with validation, optimistic locking and audit. */
@Service
public class SystemPolicyService {

    public static final String SINGLE_OPERATOR_CONFIRMATION = "ENABLE SINGLE-OPERATOR MODE";

    private final PolicyRepository policyRepository;
    private final AuditService auditService;
    private final ActorProvider actorProvider;
    private final ClockProvider clock;

    public SystemPolicyService(PolicyRepository policyRepository, AuditService auditService,
            ActorProvider actorProvider, ClockProvider clock) {
        this.policyRepository = policyRepository;
        this.auditService = auditService;
        this.actorProvider = actorProvider;
        this.clock = clock;
    }

    public SystemPolicy get() {
        requireAdmin("policy-read");
        return load();
    }

    @Transactional
    public SystemPolicy update(SettingsUpdate update) {
        CurrentUser actor = requireAdmin("policy-update");
        SystemPolicy current = load();
        if (current.version() != update.version()) {
            throw new DomainException(ErrorCodes.POLICY_VERSION_CONFLICT,
                    "The policy was changed by another request");
        }
        boolean mfaRequired = update.mfaRequiredForPrivilegedRoles() == null
                ? current.mfaRequiredForPrivilegedRoles()
                : update.mfaRequiredForPrivilegedRoles();
        int auditRetention = value(update.auditRetentionDays(), current.auditRetentionDays(), 1, 3650);
        int checkRetention = value(update.checkRetentionDays(), current.checkRetentionDays(), 1, 3650);
        int findingStale = value(update.findingStaleAfterSeconds(), current.findingStaleAfterSeconds(), 60, 31_536_000);
        int findingRetention = value(update.findingRetentionDays(), current.findingRetentionDays(), 1, 3650);
        int sbomStale = value(update.sbomStaleAfterSeconds(), current.sbomStaleAfterSeconds(), 60, 31_536_000);
        int ephemeralRetention = value(update.ephemeralResourceRetentionDays(),
                current.ephemeralResourceRetentionDays(), 1, 365);
        Integer pushInterval = current.pushReportingIntervalSeconds();
        if (update.pushReportingIntervalProvided()) {
            pushInterval = update.pushReportingIntervalSeconds();
            if (pushInterval != null && pushInterval < 30) {
                throw new DomainException(ErrorCodes.POLICY_INVALID,
                        "pushReportingIntervalSeconds must be at least 30 or null");
            }
        }
        SystemPolicy updated = current.withSettings(current.singleOperatorMode(), mfaRequired, auditRetention,
                checkRetention, findingStale, findingRetention, sbomStale, ephemeralRetention, pushInterval,
                actor.id(), clock.now());
        persist(updated, current);
        auditService.success(actor.auditActor(), AuditAction.POLICY_CHANGED, AuditSeverity.INFO,
                AuditEvent.TARGET_POLICY, "1", details(current, updated));
        return load();
    }

    @Transactional
    public SystemPolicy setSingleOperatorMode(boolean enabled, String confirmation, int version) {
        CurrentUser actor = requireAdmin("policy-single-operator");
        SystemPolicy current = load();
        if (current.version() != version) {
            throw new DomainException(ErrorCodes.POLICY_VERSION_CONFLICT,
                    "The policy was changed by another request");
        }
        if (enabled && !SINGLE_OPERATOR_CONFIRMATION.equals(confirmation)) {
            throw new DomainException(ErrorCodes.POLICY_CONFIRMATION_REQUIRED,
                    "Enabling single-operator mode requires the confirmation value");
        }
        SystemPolicy updated = current.withSingleOperatorMode(enabled, actor.id(), clock.now());
        persist(updated, current);
        auditService.record(actor.auditActor(), AuditAction.POLICY_CHANGED, AuditSeverity.HIGH,
                AuditEvent.TARGET_POLICY, "1", io.k9ops.domain.audit.AuditOutcome.SUCCESS, false,
                details(current, updated));
        return load();
    }

    public SecurityWarnings warnings() {
        actorProvider.requireCurrent();
        return new SecurityWarnings(load().singleOperatorMode());
    }

    /** Warning state exposed on the public login response; no identity is required. */
    public SecurityWarnings loginWarnings() {
        return new SecurityWarnings(load().singleOperatorMode());
    }

    private void persist(SystemPolicy updated, SystemPolicy current) {
        if (!policyRepository.update(updated)) {
            throw new DomainException(ErrorCodes.POLICY_VERSION_CONFLICT,
                    "The policy was changed by another request");
        }
    }

    private Map<String, Object> details(SystemPolicy before, SystemPolicy after) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("previous", snapshot(before));
        details.put("updated", snapshot(after));
        return details;
    }

    private Map<String, Object> snapshot(SystemPolicy policy) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("singleOperatorMode", policy.singleOperatorMode());
        values.put("mfaRequiredForPrivilegedRoles", policy.mfaRequiredForPrivilegedRoles());
        values.put("auditRetentionDays", policy.auditRetentionDays());
        values.put("checkRetentionDays", policy.checkRetentionDays());
        values.put("findingStaleAfterSeconds", policy.findingStaleAfterSeconds());
        values.put("findingRetentionDays", policy.findingRetentionDays());
        values.put("sbomStaleAfterSeconds", policy.sbomStaleAfterSeconds());
        values.put("ephemeralResourceRetentionDays", policy.ephemeralResourceRetentionDays());
        values.put("pushReportingIntervalSeconds", policy.pushReportingIntervalSeconds());
        return values;
    }

    private int value(Integer requested, int fallback, int min, int max) {
        int value = requested == null ? fallback : requested;
        if (value < min || value > max) {
            throw new DomainException(ErrorCodes.POLICY_INVALID,
                    "Policy value must be between " + min + " and " + max);
        }
        return value;
    }

    private CurrentUser requireAdmin(String operation) {
        CurrentUser actor = actorProvider.requireCurrent();
        if (!actor.isAdmin()) {
            auditService.denied(actor.auditActor(), AuditAction.AUTHZ_DENIED, AuditEvent.TARGET_POLICY, "1",
                    Map.of("operation", operation));
            throw new DomainException(ErrorCodes.AUTH_FORBIDDEN, "Administrator role is required");
        }
        return actor;
    }

    private SystemPolicy load() {
        return policyRepository.find().orElseThrow(
                () -> new DomainException(ErrorCodes.AUTH_REQUIRED, "The installation is not complete"));
    }
}

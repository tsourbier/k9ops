package io.k9ops.domain.policy;

import java.time.Instant;
import java.util.UUID;

/** Singleton instance policy. Only one row exists, created by the installer. */
public record SystemPolicy(
        short id,
        boolean singleOperatorMode,
        boolean mfaRequiredForPrivilegedRoles,
        int auditRetentionDays,
        int checkRetentionDays,
        int findingStaleAfterSeconds,
        int findingRetentionDays,
        int sbomStaleAfterSeconds,
        int ephemeralResourceRetentionDays,
        Integer pushReportingIntervalSeconds,
        Integer executionLogRetentionDays,
        Instant installationCompletedAt,
        UUID updatedByUserId,
        Instant updatedAt,
        int version) {

    public static final short SINGLETON_ID = 1;

    public static SystemPolicy defaults(Instant now, UUID updatedBy) {
        return new SystemPolicy(SINGLETON_ID, false, true, 365, 30, 86400, 90, 604800, 7,
                null, null, now, updatedBy, now, 0);
    }

    public SystemPolicy withSettings(
            boolean newSingleOperatorMode,
            boolean newMfaRequired,
            int newAuditRetentionDays,
            int newCheckRetentionDays,
            int newFindingStaleAfterSeconds,
            int newFindingRetentionDays,
            int newSbomStaleAfterSeconds,
            int newEphemeralResourceRetentionDays,
            Integer newPushReportingIntervalSeconds,
            UUID newUpdatedBy,
            Instant now) {
        return new SystemPolicy(id, newSingleOperatorMode, newMfaRequired, newAuditRetentionDays,
                newCheckRetentionDays, newFindingStaleAfterSeconds, newFindingRetentionDays,
                newSbomStaleAfterSeconds, newEphemeralResourceRetentionDays, newPushReportingIntervalSeconds,
                executionLogRetentionDays, installationCompletedAt, newUpdatedBy, now, version);
    }

    public SystemPolicy withMfaRequired(boolean required, UUID newUpdatedBy, Instant now) {
        return new SystemPolicy(id, singleOperatorMode, required, auditRetentionDays, checkRetentionDays,
                findingStaleAfterSeconds, findingRetentionDays, sbomStaleAfterSeconds,
                ephemeralResourceRetentionDays, pushReportingIntervalSeconds, executionLogRetentionDays,
                installationCompletedAt, newUpdatedBy, now, version);
    }

    public SystemPolicy withSingleOperatorMode(boolean enabled, UUID newUpdatedBy, Instant now) {
        return new SystemPolicy(id, enabled, mfaRequiredForPrivilegedRoles, auditRetentionDays,
                checkRetentionDays, findingStaleAfterSeconds, findingRetentionDays, sbomStaleAfterSeconds,
                ephemeralResourceRetentionDays, pushReportingIntervalSeconds, executionLogRetentionDays,
                installationCompletedAt, newUpdatedBy, now, version);
    }
}

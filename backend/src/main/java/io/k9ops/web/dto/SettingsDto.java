package io.k9ops.web.dto;

import io.k9ops.domain.policy.SystemPolicy;
import java.time.Instant;
import java.util.UUID;

public record SettingsDto(
        boolean singleOperatorMode,
        boolean mfaRequiredForPrivilegedRoles,
        int auditRetentionDays,
        int checkRetentionDays,
        int findingStaleAfterSeconds,
        int findingRetentionDays,
        int sbomStaleAfterSeconds,
        int ephemeralResourceRetentionDays,
        Integer pushReportingIntervalSeconds,
        Instant installationCompletedAt,
        UUID updatedByUserId,
        Instant updatedAt,
        int version) {

    public static SettingsDto from(SystemPolicy policy) {
        return new SettingsDto(policy.singleOperatorMode(), policy.mfaRequiredForPrivilegedRoles(),
                policy.auditRetentionDays(), policy.checkRetentionDays(), policy.findingStaleAfterSeconds(),
                policy.findingRetentionDays(), policy.sbomStaleAfterSeconds(),
                policy.ephemeralResourceRetentionDays(), policy.pushReportingIntervalSeconds(),
                policy.installationCompletedAt(), policy.updatedByUserId(), policy.updatedAt(), policy.version());
    }
}

package io.k9ops.application.policy;

public record SettingsUpdate(
        Boolean mfaRequiredForPrivilegedRoles,
        Integer auditRetentionDays,
        Integer checkRetentionDays,
        Integer findingStaleAfterSeconds,
        Integer findingRetentionDays,
        Integer sbomStaleAfterSeconds,
        Integer ephemeralResourceRetentionDays,
        Integer pushReportingIntervalSeconds,
        boolean pushReportingIntervalProvided,
        int version) {
}

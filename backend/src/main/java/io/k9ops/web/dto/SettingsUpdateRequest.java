package io.k9ops.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record SettingsUpdateRequest(
        Boolean mfaRequiredForPrivilegedRoles,
        @Min(1) @Max(3650) Integer auditRetentionDays,
        @Min(1) @Max(3650) Integer checkRetentionDays,
        @Min(60) @Max(31536000) Integer findingStaleAfterSeconds,
        @Min(1) @Max(3650) Integer findingRetentionDays,
        @Min(60) @Max(31536000) Integer sbomStaleAfterSeconds,
        @Min(1) @Max(365) Integer ephemeralResourceRetentionDays,
        @Min(30) Integer pushReportingIntervalSeconds,
        @Min(0) int version) {
}

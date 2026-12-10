package io.k9ops.domain.identity;

import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;

/** Display name value object: trimmed, 1-120 characters. */
public record DisplayName(String value) {

    public static DisplayName of(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new DomainException(ErrorCodes.VALIDATION_FAILED, "Display name is required");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 120) {
            throw new DomainException(ErrorCodes.VALIDATION_FAILED, "Display name must be at most 120 characters");
        }
        return new DisplayName(trimmed);
    }
}

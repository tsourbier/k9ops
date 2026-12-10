package io.k9ops.web.dto;

import io.k9ops.domain.identity.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record UserUpdateRequest(
        @Email @Size(max = 255) String email,
        @Size(min = 1, max = 120) String displayName,
        UserRole role,
        @Min(0) int version) {
}

package io.k9ops.web.dto;

import io.k9ops.domain.identity.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UserCreateRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 1, max = 120) String displayName,
        @NotNull UserRole role) {
}

package io.k9ops.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record MfaEnrollmentVerifyRequest(@NotBlank @Pattern(regexp = "^[0-9]{6}$") String code) {
}

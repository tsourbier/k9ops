package io.k9ops.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record SingleOperatorModeRequest(@NotNull Boolean enabled, String confirmation, @Min(0) int version) {
}

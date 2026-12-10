package io.k9ops.web.dto;

import io.k9ops.application.policy.SecurityWarnings;

public record SecurityWarningsDto(boolean singleOperatorModeEnabled) {

    public static SecurityWarningsDto from(SecurityWarnings warnings) {
        return new SecurityWarningsDto(warnings.singleOperatorModeEnabled());
    }
}

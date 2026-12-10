package io.k9ops.web.dto;

import io.k9ops.domain.identity.SessionState;

public record LoginResponse(SessionState state, UserDto user, SecurityWarningsDto securityWarnings) {
}

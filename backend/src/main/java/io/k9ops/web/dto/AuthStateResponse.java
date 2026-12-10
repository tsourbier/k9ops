package io.k9ops.web.dto;

import io.k9ops.domain.identity.SessionState;

public record AuthStateResponse(SessionState state, UserDto user, SecurityWarningsDto securityWarnings) {
}

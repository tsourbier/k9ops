package io.k9ops.web.dto;

import io.k9ops.domain.identity.SessionState;
import java.time.Instant;

public record MeResponse(UserDto user, SessionState sessionState, Instant sessionExpiresAt,
        SecurityWarningsDto securityWarnings) {
}

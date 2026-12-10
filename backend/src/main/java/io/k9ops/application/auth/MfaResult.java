package io.k9ops.application.auth;

import io.k9ops.domain.identity.SessionState;

public record MfaResult(String rawToken, SessionState state) {
}

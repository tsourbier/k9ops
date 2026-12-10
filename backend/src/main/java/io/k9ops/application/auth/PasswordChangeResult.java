package io.k9ops.application.auth;

import io.k9ops.domain.identity.SessionState;

public record PasswordChangeResult(String rawToken, SessionState state) {
}

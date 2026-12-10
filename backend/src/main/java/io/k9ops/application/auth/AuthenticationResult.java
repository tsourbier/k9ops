package io.k9ops.application.auth;

import io.k9ops.domain.identity.SessionState;
import io.k9ops.domain.identity.User;

public record AuthenticationResult(User user, String rawToken, SessionState state) {
}

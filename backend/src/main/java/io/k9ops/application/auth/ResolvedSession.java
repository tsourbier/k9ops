package io.k9ops.application.auth;

import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserSession;

public record ResolvedSession(UserSession session, User user) {
}

package io.k9ops.application.auth;

import io.k9ops.domain.identity.UserSession;

/** A freshly issued token and its persisted session. The raw token is returned once. */
public record IssuedSession(String rawToken, UserSession session) {
}

package io.k9ops.application.auth;

import java.time.Instant;

public record MfaEnrollmentStart(String secret, String otpauthUri, Instant expiresAt) {
}

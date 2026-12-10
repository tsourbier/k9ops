package io.k9ops.web.dto;

import java.time.Instant;

public record MfaEnrollmentStartResponse(String secret, String otpauthUri, Instant expiresAt) {
}

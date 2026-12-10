package io.k9ops.domain.identity;

import java.time.Instant;
import java.util.UUID;

/** Immutable user aggregate projection. */
public record User(
        UUID id,
        String email,
        String displayName,
        String passwordHash,
        UserRole role,
        boolean mfaEnabled,
        String mfaSecretRef,
        Instant mfaEnrolledAt,
        Instant mfaEnrollmentStartedAt,
        boolean mustChangePassword,
        Instant passwordChangedAt,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        int version) {

    public boolean isActiveAdmin() {
        return active && role == UserRole.ADMIN;
    }

    public boolean isPrivileged() {
        return role.isPrivileged();
    }

    public User withProfile(String newEmail, String newDisplayName, Instant at) {
        return new User(id, newEmail, newDisplayName, passwordHash, role, mfaEnabled, mfaSecretRef,
                mfaEnrolledAt, mfaEnrollmentStartedAt, mustChangePassword, passwordChangedAt, active,
                createdAt, at, version);
    }

    public User withRole(UserRole newRole, Instant at) {
        return new User(id, email, displayName, passwordHash, newRole, mfaEnabled, mfaSecretRef,
                mfaEnrolledAt, mfaEnrollmentStartedAt, mustChangePassword, passwordChangedAt, active,
                createdAt, at, version);
    }

    public User withActive(boolean newActive, Instant at) {
        return new User(id, email, displayName, passwordHash, role, mfaEnabled, mfaSecretRef,
                mfaEnrolledAt, mfaEnrollmentStartedAt, mustChangePassword, passwordChangedAt, newActive,
                createdAt, at, version);
    }

    public User withPassword(String newHash, boolean mustChange, Instant at) {
        return new User(id, email, displayName, newHash, role, mfaEnabled, mfaSecretRef,
                mfaEnrolledAt, mfaEnrollmentStartedAt, mustChange, at, active,
                createdAt, at, version);
    }

    public User withMfaPending(String secretRef, Instant at) {
        return new User(id, email, displayName, passwordHash, role, false, secretRef,
                null, at, mustChangePassword, passwordChangedAt, active, createdAt, at, version);
    }

    public User withMfaEnrolled(String secretRef, Instant at) {
        return new User(id, email, displayName, passwordHash, role, true, secretRef,
                at, null, mustChangePassword, passwordChangedAt, active, createdAt, at, version);
    }

    public User withMfaCleared(Instant at) {
        return new User(id, email, displayName, passwordHash, role, false, null,
                null, null, mustChangePassword, passwordChangedAt, active, createdAt, at, version);
    }
}

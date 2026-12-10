package io.k9ops.domain.identity;

public enum SessionState {
    PASSWORD_CHANGE_REQUIRED,
    MFA_ENROLLMENT_REQUIRED,
    MFA_CHALLENGE_REQUIRED,
    ACTIVE;

    public boolean isActive() {
        return this == ACTIVE;
    }

    public boolean isRestricted() {
        return this != ACTIVE;
    }
}

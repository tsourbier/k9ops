package io.k9ops.domain.identity;

public enum RevokeReason {
    LOGOUT,
    PASSWORD_CHANGED,
    PASSWORD_RESET,
    DEACTIVATED,
    MFA_RESET,
    ADMIN_REVOKED,
    SECURITY
}

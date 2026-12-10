package io.k9ops.domain.identity;

public enum UserStatus {
    ACTIVE,
    INACTIVE;

    public static UserStatus of(boolean active) {
        return active ? ACTIVE : INACTIVE;
    }
}

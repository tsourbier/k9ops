package io.k9ops.domain.identity;

public enum UserRole {
    ADMIN,
    OPERATOR,
    VIEWER;

    public boolean isPrivileged() {
        return this == ADMIN || this == OPERATOR;
    }

    public static UserRole parse(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Role is required");
        }
        return UserRole.valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
    }
}

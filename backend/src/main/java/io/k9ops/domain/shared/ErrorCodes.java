package io.k9ops.domain.shared;

/** Stable machine-readable error codes shared by the API and the CLI. */
public final class ErrorCodes {

    public static final String VALIDATION_FAILED = "VALIDATION_FAILED";
    public static final String AUTH_INVALID_CREDENTIALS = "AUTH_INVALID_CREDENTIALS";
    public static final String AUTH_REQUIRED = "AUTH_REQUIRED";
    public static final String AUTH_FORBIDDEN = "AUTH_FORBIDDEN";
    public static final String AUTH_THROTTLED = "AUTH_THROTTLED";
    public static final String SESSION_INVALID = "SESSION_INVALID";
    public static final String SESSION_STATE_CONFLICT = "SESSION_STATE_CONFLICT";
    public static final String INSTALL_ALREADY_COMPLETE = "INSTALL_ALREADY_COMPLETE";
    public static final String USER_EMAIL_CONFLICT = "USER_EMAIL_CONFLICT";
    public static final String USER_LAST_ADMIN = "USER_LAST_ADMIN";
    public static final String USER_VERSION_CONFLICT = "USER_VERSION_CONFLICT";
    public static final String USER_NOT_FOUND = "USER_NOT_FOUND";
    public static final String POLICY_CONFIRMATION_REQUIRED = "POLICY_CONFIRMATION_REQUIRED";
    public static final String POLICY_VERSION_CONFLICT = "POLICY_VERSION_CONFLICT";
    public static final String POLICY_INVALID = "POLICY_INVALID";
    public static final String SECRETS_UNAVAILABLE = "SECRETS_UNAVAILABLE";
    public static final String CSRF_REJECTED = "CSRF_REJECTED";
    public static final String NOT_FOUND = "NOT_FOUND";
    public static final String METHOD_NOT_ALLOWED = "METHOD_NOT_ALLOWED";
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    private ErrorCodes() {
    }
}

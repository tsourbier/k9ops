package io.k9ops.domain.identity;

import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.util.Locale;

/** Password rules from the specification: 12-128 code points, not whitespace-only. */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 128;

    private PasswordPolicy() {
    }

    public static void validate(String password) {
        if (password == null || password.isEmpty()) {
            throw invalid("Password is required");
        }
        int length = password.codePointCount(0, password.length());
        if (length < MIN_LENGTH) {
            throw invalid("Password must be at least " + MIN_LENGTH + " characters");
        }
        if (length > MAX_LENGTH) {
            throw invalid("Password must be at most " + MAX_LENGTH + " characters");
        }
        if (password.trim().isEmpty()) {
            throw invalid("Password must not be whitespace only");
        }
    }

    /** Rejects passwords that are obviously derived from the identity. */
    public static void validate(String email, String displayName, String password) {
        validate(password);
        String lower = password.toLowerCase(Locale.ROOT);
        String localPart = email == null ? "" : email.split("@")[0].toLowerCase(Locale.ROOT);
        if (localPart.length() >= 4 && lower.contains(localPart)) {
            throw invalid("Password must not contain the email address");
        }
        String normalizedName = displayName == null ? "" : displayName.toLowerCase(Locale.ROOT).replace(" ", "");
        if (normalizedName.length() >= 4 && lower.replace(" ", "").contains(normalizedName)) {
            throw invalid("Password must not contain the display name");
        }
    }

    private static DomainException invalid(String message) {
        return new DomainException(ErrorCodes.VALIDATION_FAILED, message);
    }
}

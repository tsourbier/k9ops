package io.k9ops.domain.identity;

import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.util.Locale;
import java.util.regex.Pattern;

/** Normalized login email. Instances are always trimmed, lowercased and validated. */
public record EmailAddress(String value) {

    private static final Pattern PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    public static final int MAX_LENGTH = 255;

    public static EmailAddress of(String raw) {
        if (raw == null) {
            throw new DomainException(ErrorCodes.VALIDATION_FAILED, "Email address is required");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty() || normalized.length() > MAX_LENGTH
                || !PATTERN.matcher(normalized).matches()) {
            throw new DomainException(ErrorCodes.VALIDATION_FAILED, "A valid email address is required");
        }
        return new EmailAddress(normalized);
    }

    public static String normalize(String raw) {
        return of(raw).value();
    }

    @Override
    public String toString() {
        return value;
    }
}

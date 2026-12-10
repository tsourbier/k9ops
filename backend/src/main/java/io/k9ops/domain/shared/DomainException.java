package io.k9ops.domain.shared;

/** A rule violation expressed with a stable code that adapters can translate. */
public class DomainException extends RuntimeException {

    private final String code;
    private final long retryAfterSeconds;

    public DomainException(String code, String message) {
        this(code, message, 0L);
    }

    public DomainException(String code, String message, long retryAfterSeconds) {
        super(message);
        this.code = code;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public String code() {
        return code;
    }

    public long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}

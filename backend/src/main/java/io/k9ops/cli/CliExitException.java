package io.k9ops.cli;

/** Carries a deterministic CLI exit code and an optional message. */
public class CliExitException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private final int exitCode;

    public CliExitException(int exitCode, String message) {
        super(message);
        this.exitCode = exitCode;
    }

    public int exitCode() {
        return exitCode;
    }
}

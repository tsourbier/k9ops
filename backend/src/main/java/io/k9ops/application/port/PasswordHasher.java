package io.k9ops.application.port;

public interface PasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String encodedHash);

    /** Fixed hash used to equalize timing for unknown accounts. */
    String dummyHash();
}

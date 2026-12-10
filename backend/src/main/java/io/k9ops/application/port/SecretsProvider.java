package io.k9ops.application.port;

import java.util.Optional;

/** External secret storage. No plaintext secret is ever written to PostgreSQL. */
public interface SecretsProvider {

    /** Stores the secret and returns the opaque reference used to read it later. */
    String put(String path, String plaintext);

    Optional<String> get(String path);

    void delete(String path);

    boolean isReachable();
}

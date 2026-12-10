package io.k9ops.adapters.security;

import io.k9ops.application.port.PasswordHasher;
import java.util.UUID;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;

/** Argon2id with OWASP-aligned parameters: 19 MiB, 2 iterations, 1 lane. */
@Component
public class Argon2PasswordHasher implements PasswordHasher {

    private final Argon2PasswordEncoder encoder = new Argon2PasswordEncoder(16, 32, 1, 19456, 2);
    private final String dummyHash;

    public Argon2PasswordHasher() {
        this.dummyHash = encoder.encode("k9ops-dummy-" + UUID.randomUUID());
    }

    @Override
    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String encodedHash) {
        return encodedHash != null && encoder.matches(rawPassword, encodedHash);
    }

    @Override
    public String dummyHash() {
        return dummyHash;
    }
}

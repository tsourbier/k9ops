package io.k9ops.integration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.SecureRandom;
import java.util.Set;

final class MigrationSupport {

    private MigrationSupport() {
    }

    static Path keyFile() {
        try {
            Path directory = Files.createTempDirectory("k9ops-migration-secrets");
            Path key = directory.resolve("local.key");
            byte[] bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
            Files.write(key, bytes);
            Files.setPosixFilePermissions(key,
                    Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            return key;
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
}

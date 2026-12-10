package io.k9ops.integration.install;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.SecureRandom;
import java.util.Set;

final class InstallerSupport {

    private InstallerSupport() {
    }

    static Path secretsDirectory() {
        try {
            Path directory = Files.createTempDirectory("k9ops-installer-secrets");
            Path key = directory.resolve("local.key");
            byte[] bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
            Files.write(key, bytes);
            Files.setPosixFilePermissions(key,
                    Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            return directory;
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
}

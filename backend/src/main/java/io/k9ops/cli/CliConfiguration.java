package io.k9ops.cli;

import io.k9ops.application.port.SecretsProvider;
import io.k9ops.config.K9OpsProperties;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Fail-closed configuration checks for the CLI. */
@Component
public class CliConfiguration {

    private final K9OpsProperties properties;
    private final SecretsProvider secretsProvider;

    public CliConfiguration(K9OpsProperties properties, SecretsProvider secretsProvider) {
        this.properties = properties;
        this.secretsProvider = secretsProvider;
    }

    public void validate() {
        require("K9OPS_DB_URL");
        require("K9OPS_DB_USER");
        require("K9OPS_DB_PASSWORD");
        String provider = properties.getSecrets().getProvider();
        if (provider == null || provider.isBlank()) {
            throw new CliExitException(4, "K9OPS_SECRETS_PROVIDER is required.");
        }
        if (provider.equalsIgnoreCase("openbao")) {
            require("K9OPS_OPENBAO_ADDR");
            require("K9OPS_OPENBAO_TOKEN");
        } else if (provider.equalsIgnoreCase("local")) {
            require("K9OPS_LOCAL_SECRET_KEY_FILE");
            validateKeyFile(properties.getSecrets().getLocal().getKeyFile());
        } else {
            throw new CliExitException(3, "K9OPS_SECRETS_PROVIDER must be 'openbao' or 'local'.");
        }
        if (!secretsProvider.isReachable()) {
            throw new CliExitException(4, "The configured secrets provider is not reachable.");
        }
    }

    private void require(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new CliExitException(4, name + " is required.");
        }
    }

    private void validateKeyFile(String keyFile) {
        if (keyFile == null || keyFile.isBlank()) {
            throw new CliExitException(4, "K9OPS_LOCAL_SECRET_KEY_FILE is required for the local provider.");
        }
        Path path = Path.of(keyFile);
        if (!Files.exists(path)) {
            throw new CliExitException(4, "The local secrets key file does not exist.");
        }
        try {
            Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(path);
            boolean exposed = permissions.contains(PosixFilePermission.GROUP_READ)
                    || permissions.contains(PosixFilePermission.GROUP_WRITE)
                    || permissions.contains(PosixFilePermission.OTHERS_READ)
                    || permissions.contains(PosixFilePermission.OTHERS_WRITE);
            if (exposed) {
                throw new CliExitException(4, "The local secrets key file must be readable only by its owner.");
            }
        } catch (java.io.IOException e) {
            throw new CliExitException(4, "The local secrets key file permissions could not be verified.");
        }
    }
}

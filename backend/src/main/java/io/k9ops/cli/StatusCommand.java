package io.k9ops.cli;

import io.k9ops.application.port.PolicyRepository;
import io.k9ops.application.port.SecretsProvider;
import io.k9ops.application.port.UserRepository;
import io.k9ops.domain.policy.SystemPolicy;
import java.util.Optional;
import org.flywaydb.core.Flyway;
import org.springframework.stereotype.Component;

/** Optional operator helper: installation state without personal data. */
@Component
public class StatusCommand {

    private final PolicyRepository policyRepository;
    private final UserRepository userRepository;
    private final SecretsProvider secretsProvider;
    private final Flyway flyway;
    private final CliConfiguration configuration;

    public StatusCommand(PolicyRepository policyRepository, UserRepository userRepository,
            SecretsProvider secretsProvider, Flyway flyway, CliConfiguration configuration) {
        this.policyRepository = policyRepository;
        this.userRepository = userRepository;
        this.secretsProvider = secretsProvider;
        this.flyway = flyway;
        this.configuration = configuration;
    }

    public int run(String[] args) {
        configuration.validate();
        Optional<SystemPolicy> policy = policyRepository.find();
        boolean installed = policy.map(value -> value.installationCompletedAt() != null).orElse(false);
        String schemaVersion = flyway.info().current() == null
                ? "none"
                : flyway.info().current().getVersion().getVersion();
        System.out.println("Installed: " + (installed ? "yes" : "no"));
        System.out.println("Schema version: " + schemaVersion);
        System.out.println("Secrets provider: " + (secretsProvider.isReachable() ? "reachable" : "unreachable"));
        System.out.println("Active administrators: " + installedAdmins());
        System.out.println("Active users: " + userRepository.countActiveUsers());
        return 0;
    }

    private long installedAdmins() {
        return userRepository.countActiveAdmins();
    }
}

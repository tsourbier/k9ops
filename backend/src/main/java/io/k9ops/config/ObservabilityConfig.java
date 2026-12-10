package io.k9ops.config;

import io.k9ops.application.port.SecretsProvider;
import org.flywaydb.core.Flyway;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ObservabilityConfig {

    /** Readiness must fail until Flyway reports a complete schema. */
    @Bean
    public HealthIndicator flywayHealthIndicator(Flyway flyway) {
        return () -> {
            try {
                var current = flyway.info().current();
                int pending = flyway.info().pending().length;
                if (current == null || pending > 0) {
                    return Health.down()
                            .withDetail("schemaVersion", current == null ? "none" : current.getVersion().getVersion())
                            .withDetail("pending", pending)
                            .build();
                }
                return Health.up().withDetail("schemaVersion", current.getVersion().getVersion()).build();
            } catch (RuntimeException e) {
                return Health.down().build();
            }
        };
    }

    /** Readiness must fail when MFA secrets cannot be read or written. */
    @Bean
    public HealthIndicator secretsProviderHealthIndicator(SecretsProvider secretsProvider) {
        return () -> {
            try {
                return secretsProvider.isReachable()
                        ? Health.up().withDetail("provider", "reachable").build()
                        : Health.down().withDetail("provider", "unreachable").build();
            } catch (RuntimeException e) {
                return Health.down().withDetail("provider", "unreachable").build();
            }
        };
    }
}

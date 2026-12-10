package io.k9ops.config;

import io.k9ops.adapters.secrets.local.LocalEncryptedSecretsProvider;
import io.k9ops.adapters.secrets.openbao.OpenBaoSecretsProvider;
import io.k9ops.application.auth.SessionTimeouts;
import io.k9ops.application.install.InstallationSettings;
import io.k9ops.application.port.ClockProvider;
import io.k9ops.application.port.SecretsProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableConfigurationProperties(K9OpsProperties.class)
@EnableScheduling
public class ApplicationConfig {

    @Bean
    public ClockProvider clockProvider() {
        return ClockProvider.system();
    }

    @Bean
    public SessionTimeouts sessionTimeouts(K9OpsProperties properties) {
        K9OpsProperties.Security security = properties.getSecurity();
        return new SessionTimeouts(
                java.time.Duration.ofMinutes(security.getSessionIdleMinutes()),
                java.time.Duration.ofHours(security.getSessionAbsoluteHours()),
                java.time.Duration.ofMinutes(security.getRestrictedSessionMinutes()));
    }

    @Bean
    public InstallationSettings installationSettings(K9OpsProperties properties) {
        return new InstallationSettings(properties.getInstallation().getAdvisoryLockKey());
    }

    @Bean
    @ConditionalOnProperty(name = "k9ops.secrets.provider", havingValue = "local", matchIfMissing = true)
    public SecretsProvider localSecretsProvider(K9OpsProperties properties) {
        return new LocalEncryptedSecretsProvider(properties.getSecrets().getLocal());
    }

    @Bean
    @ConditionalOnProperty(name = "k9ops.secrets.provider", havingValue = "openbao")
    public SecretsProvider openBaoSecretsProvider(K9OpsProperties properties, ObjectMapper objectMapper) {
        return new OpenBaoSecretsProvider(properties.getSecrets().getOpenbao(), objectMapper);
    }
}

package io.k9ops.application.auth;

import io.k9ops.application.port.ClockProvider;
import io.k9ops.application.port.SecretsProvider;
import io.k9ops.application.port.UserRepository;
import io.k9ops.domain.identity.User;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Clears abandoned pending MFA enrollments after 24 hours. */
@Component
public class MfaHousekeeping {

    private static final Logger LOG = LoggerFactory.getLogger(MfaHousekeeping.class);

    private final UserRepository userRepository;
    private final SecretsProvider secretsProvider;
    private final ClockProvider clock;

    public MfaHousekeeping(UserRepository userRepository, SecretsProvider secretsProvider, ClockProvider clock) {
        this.userRepository = userRepository;
        this.secretsProvider = secretsProvider;
        this.clock = clock;
    }

    @Scheduled(cron = "0 30 * * * *")
    public void purge() {
        List<User> pending = userRepository.findPendingMfaBefore(clock.now().minus(Duration.ofHours(24)));
        int cleared = 0;
        for (User user : pending) {
            if (user.mfaSecretRef() == null) {
                continue;
            }
            try {
                secretsProvider.delete(user.mfaSecretRef());
            } catch (RuntimeException e) {
                LOG.warn("Could not delete an abandoned MFA secret reference");
            }
            if (userRepository.update(user.withMfaCleared(clock.now()))) {
                cleared++;
            }
        }
        if (cleared > 0) {
            LOG.info("Cleared {} abandoned MFA enrollments", cleared);
        }
    }
}

package io.k9ops.application.auth;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Removes login-attempt rows older than 24 hours. */
@Component
public class LoginAttemptHousekeeping {

    private static final Logger LOG = LoggerFactory.getLogger(LoginAttemptHousekeeping.class);

    private final LoginThrottleService throttleService;

    public LoginAttemptHousekeeping(LoginThrottleService throttleService) {
        this.throttleService = throttleService;
    }

    @Scheduled(cron = "0 25 * * * *")
    public void purge() {
        int removed = throttleService.purgeOlderThan(Duration.ofHours(24));
        if (removed > 0) {
            LOG.info("Removed {} login attempt rows", removed);
        }
    }
}
